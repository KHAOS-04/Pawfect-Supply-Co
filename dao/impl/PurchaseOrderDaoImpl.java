package pawfectsupplyco.dao.impl;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import pawfectsupplyco.dao.BaseDao;
import pawfectsupplyco.dao.PurchaseOrderDao;
import pawfectsupplyco.model.PurchaseOrder;
import pawfectsupplyco.model.PurchaseOrderItem;
import pawfectsupplyco.model.StatusChange;
import pawfectsupplyco.util.BusinessRuleException;
import pawfectsupplyco.util.DaoException;

public class PurchaseOrderDaoImpl extends BaseDao implements PurchaseOrderDao {

    private static final int PO_DIGITS = 4;

    // Header columns come from the summary view, which already joins the supplier and approver names.
    private static final String SELECT_HEADER =
            "SELECT po_number, supplier_id, supplier_name, order_date, expected_delivery, status, total_amount, "
            + "approved_by_name, ordered_at, approved_at, closed_at, cancelled_at, status_reason "
            + "FROM v_purchase_order_summary ";

    // Only an Active Manager or Admin may approve, cancel or close an order (checked again in SQL).
    private static final String APPROVER_SQL =
            "SELECT 1 FROM employees WHERE employee_id = ? AND status = 'Active' AND role IN ('Manager', 'Admin')";

    /** "PO-2026": the year comes from the order date, so each year restarts at 0001. */
    private static String poPrefix(LocalDate orderDate) {
        return "PO-" + orderDate.getYear();
    }

    // ------------------------------------------------------------------
    // Create (header + lines in ONE transaction)
    // ------------------------------------------------------------------

    @Override
    public String createDraft(PurchaseOrder header, List<PurchaseOrderItem> lines) {
        return create(header, lines, null);
    }

    @Override
    public String createOrdered(PurchaseOrder header, List<PurchaseOrderItem> lines, String approvedBy) {
        return create(header, lines, approvedBy);
    }

    // approvedByOrNull = null saves a Draft; otherwise the order is approved and sent at once (Ordered).
    private String create(PurchaseOrder header, List<PurchaseOrderItem> lines, String approvedByOrNull) {
        boolean approved = approvedByOrNull != null;
        String status = approved ? PurchaseOrder.ORDERED : PurchaseOrder.DRAFT;
        Connection conn = null;
        try {
            conn = getConnection();
            beginTransaction(conn);

            // 0. Lock the supplier and check it is Active, inside the transaction,
            //    so it cannot become Inactive between the check and the insert.
            requireActiveSupplier(conn, header.getSupplierId());
            if (approved) {
                requireApprover(conn, approvedByOrNull);
            }

            // 1. Reserve the PO number (row lock on id_sequences).
            String poNumber = generateId(conn, poPrefix(header.getOrderDate()), PO_DIGITS);

            // 2. Header, with total 0 for now. An approved order also records who approved it and when.
            String headerSql = "INSERT INTO purchase_orders (po_number, supplier_id, order_date, expected_delivery, "
                    + "status, total_amount, ordered_at, approved_by, approved_at) VALUES (?, ?, ?, ?, ?, 0, ?, ?, ?)";
            try (PreparedStatement ps = conn.prepareStatement(headerSql)) {
                Timestamp now = approved ? Timestamp.valueOf(LocalDateTime.now()) : null;
                ps.setString(1, poNumber);
                ps.setString(2, header.getSupplierId());
                ps.setDate(3, Date.valueOf(header.getOrderDate()));
                ps.setDate(4, header.getExpectedDelivery() == null ? null : Date.valueOf(header.getExpectedDelivery()));
                ps.setString(5, status);
                ps.setTimestamp(6, now);
                ps.setString(7, approvedByOrNull);
                ps.setTimestamp(8, now);
                ps.executeUpdate();
            }

            // 3. Lines (one-to-many: one PO has many items).
            String lineSql = "INSERT INTO purchase_order_items (po_number, product_id, quantity, unit_cost) "
                    + "VALUES (?, ?, ?, ?)";
            try (PreparedStatement ps = conn.prepareStatement(lineSql)) {
                for (PurchaseOrderItem line : lines) {
                    ps.setString(1, poNumber);
                    ps.setString(2, line.getProductId());
                    ps.setInt(3, line.getQuantity());
                    ps.setBigDecimal(4, line.getUnitCost());
                    ps.addBatch();
                }
                ps.executeBatch();
            }

            // 4. The total is computed by the database from the saved lines,
            //    so it can never disagree with them.
            recomputeTotal(conn, poNumber);

            // 5. An order that starts as Ordered gets its first status-log row now.
            if (approved) {
                insertStatusLog(conn, poNumber, null, PurchaseOrder.ORDERED, approvedByOrNull,
                        "Created, approved and sent to the supplier");
            }

            commit(conn);
            header.setPoNumber(poNumber);
            header.setStatus(status);
            return poNumber;
        } catch (SQLException e) {
            rollbackQuietly(conn);
            if (isMissingParent(e)) {
                throw new BusinessRuleException("The selected supplier or a product no longer exists. Please reopen the form.");
            }
            if (isDuplicateKey(e, "uq_po_product")) {
                throw new BusinessRuleException("The same product appears twice in this order.");
            }
            throw new DaoException("Could not save the purchase order.", e);
        } catch (RuntimeException e) {
            rollbackQuietly(conn);
            throw e;
        } finally {
            restoreAutoCommit(conn);
            closeQuietly(conn);
        }
    }

    /** New orders (Draft or Ordered) may only go to Active suppliers. */
    private void requireActiveSupplier(Connection conn, String supplierId) throws SQLException {
        String sql = "SELECT supplier_name, status FROM suppliers WHERE supplier_id = ? FOR UPDATE";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, supplierId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new BusinessRuleException("The selected supplier no longer exists.", "supplier");
                }
                if (!"Active".equals(rs.getString("status"))) {
                    throw new BusinessRuleException(rs.getString("supplier_name")
                            + " is Inactive. New orders can only be made with Active suppliers.", "supplier");
                }
            }
        }
    }

    /** The approver must be an Active Manager or Admin (checked inside the transaction). */
    private void requireApprover(Connection conn, String employeeId) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(APPROVER_SQL)) {
            ps.setString(1, employeeId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new BusinessRuleException("Only a Manager or Admin can approve a purchase order.", "approver");
                }
            }
        }
    }

    private void recomputeTotal(Connection conn, String poNumber) throws SQLException {
        String sql = "UPDATE purchase_orders SET total_amount = "
                + "(SELECT COALESCE(SUM(quantity * unit_cost), 0) FROM purchase_order_items WHERE po_number = ?) "
                + "WHERE po_number = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, poNumber);
            ps.setString(2, poNumber);
            ps.executeUpdate();
        }
    }

    /**
     * Writes one row of the status log (the audit trail). Used here and by
     * GoodsReceiptDaoImpl, always inside the same transaction as the change itself.
     * changedByOrNull = null for automatic changes such as a recorded delivery.
     */
    static void insertStatusLog(Connection conn, String poNumber, String fromStatus, String toStatus,
                                String changedByOrNull, String reason) throws SQLException {
        String sql = "INSERT INTO purchase_order_status_log (po_number, from_status, to_status, changed_by, reason) "
                + "VALUES (?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, poNumber);
            ps.setString(2, fromStatus);
            ps.setString(3, toStatus);
            ps.setString(4, changedByOrNull);
            ps.setString(5, reason);
            ps.executeUpdate();
        }
    }

    // ------------------------------------------------------------------
    // Status changes. Each one is ONE transaction:
    //   1. lock the order row and read its current status,
    //   2. a guarded UPDATE whose WHERE clause only matches when the change is allowed
    //      (so a second click, or a second user, changes nothing),
    //   3. the status-log row.
    // ------------------------------------------------------------------

    @Override
    public void placeDraft(String poNumber, String approvedBy, LocalDate expectedDelivery) {
        // Draft -> Ordered only when: it is still a Draft, it has lines and a total above 0,
        // the supplier is Active, the approver is an Active Manager/Admin, and the date is today or later.
        String sql = "UPDATE purchase_orders po "
                + "JOIN suppliers s ON s.supplier_id = po.supplier_id "
                + "SET po.status = 'Ordered', po.expected_delivery = ?, po.ordered_at = NOW(), "
                + "    po.approved_by = ?, po.approved_at = NOW() "
                + "WHERE po.po_number = ? AND po.status = 'Draft' AND s.status = 'Active' "
                + "  AND po.total_amount > 0 "
                + "  AND EXISTS (SELECT 1 FROM purchase_order_items i WHERE i.po_number = po.po_number) "
                + "  AND EXISTS (" + APPROVER_SQL + ") "
                + "  AND ? >= CURDATE()";
        changeStatus(poNumber, PurchaseOrder.ORDERED, approvedBy, "Approved and sent to the supplier",
                sql, Date.valueOf(expectedDelivery), approvedBy, poNumber, approvedBy, Date.valueOf(expectedDelivery));
    }

    @Override
    public void cancel(String poNumber, String authorizedByOrNull, String reason) {
        // Allowed: Draft -> Cancelled, and Ordered -> Cancelled only if no goods were received.
        String sql = "UPDATE purchase_orders po "
                + "SET po.status = 'Cancelled', po.cancelled_at = NOW(), po.status_reason = ? "
                + "WHERE po.po_number = ? "
                + "AND (po.status = 'Draft' "
                + "     OR (po.status = 'Ordered' "
                + "         AND NOT EXISTS (SELECT 1 FROM goods_receipts gr WHERE gr.po_number = po.po_number)))";
        changeStatus(poNumber, PurchaseOrder.CANCELLED, authorizedByOrNull, reason, sql, reason, poNumber);
    }

    @Override
    public void close(String poNumber, String authorizedBy, String reason) {
        // Partially Received -> Closed. Stock and received quantities are NOT touched:
        // the unreceived balance is simply no longer expected.
        String sql = "UPDATE purchase_orders po "
                + "SET po.status = 'Closed', po.closed_at = NOW(), po.status_reason = ? "
                + "WHERE po.po_number = ? AND po.status = 'Partially Received'";
        changeStatus(poNumber, PurchaseOrder.CLOSED, authorizedBy, reason, sql, reason, poNumber);
    }

    /** Runs one guarded status UPDATE and its log row in ONE transaction. */
    private void changeStatus(String poNumber, String toStatus, String changedBy, String reason,
                              String guardedUpdateSql, Object... params) {
        Connection conn = null;
        try {
            conn = getConnection();
            beginTransaction(conn);

            // 1. Lock the order and remember its status before the change (for the log).
            String fromStatus = lockStatus(conn, poNumber);

            // 2. The guarded UPDATE: 0 rows = the change is not allowed (any more).
            int changed;
            try (PreparedStatement ps = conn.prepareStatement(guardedUpdateSql)) {
                for (int i = 0; i < params.length; i++) {
                    ps.setObject(i + 1, params[i]);
                }
                changed = ps.executeUpdate();
            }
            if (changed == 0) {
                throw new BusinessRuleException(poNumber + " is " + fromStatus
                        + " and cannot be changed to " + toStatus + " (it may have just been changed). "
                        + "The list will be refreshed.");
            }

            // 3. The audit trail.
            insertStatusLog(conn, poNumber, fromStatus, toStatus, changedBy, reason);
            commit(conn);
        } catch (SQLException e) {
            rollbackQuietly(conn);
            throw new DaoException("Could not change the status of " + poNumber + ".", e);
        } catch (RuntimeException e) {
            rollbackQuietly(conn);
            throw e;
        } finally {
            restoreAutoCommit(conn);
            closeQuietly(conn);
        }
    }

    private String lockStatus(Connection conn, String poNumber) throws SQLException {
        String sql = "SELECT status FROM purchase_orders WHERE po_number = ? FOR UPDATE";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, poNumber);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new BusinessRuleException("This purchase order no longer exists.");
                }
                return rs.getString("status");
            }
        }
    }

    // ------------------------------------------------------------------
    // Queries
    // ------------------------------------------------------------------

    @Override
    public List<PurchaseOrder> findAll(String statusOrNull, String keyword, boolean overdueOnly) {
        String sql = SELECT_HEADER
                + "WHERE (? IS NULL OR status = ?) "
                // Overdue (derived, never stored): sent but not finished, and the expected date has passed.
                + "AND (? = 0 OR (status IN ('Ordered', 'Partially Received') AND expected_delivery < CURDATE())) "
                + "AND (po_number LIKE ? OR supplier_name LIKE ?) "
                + "ORDER BY order_date DESC, po_number DESC";
        List<PurchaseOrder> list = new ArrayList<PurchaseOrder>();
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            String pattern = likePattern(keyword);
            ps.setString(1, statusOrNull);
            ps.setString(2, statusOrNull);
            ps.setInt(3, overdueOnly ? 1 : 0);
            ps.setString(4, pattern);
            ps.setString(5, pattern);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapHeader(rs));
                }
            }
        } catch (SQLException e) {
            throw new DaoException("Could not load the purchase orders.", e);
        }
        return list;
    }

    @Override
    public PurchaseOrder findHeader(String poNumber) {
        String sql = SELECT_HEADER + "WHERE po_number = ?";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, poNumber);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapHeader(rs) : null;
            }
        } catch (SQLException e) {
            throw new DaoException("Could not load the purchase order.", e);
        }
    }

    @Override
    public List<PurchaseOrderItem> findLines(String poNumber) {
        String sql = "SELECT i.po_item_id, i.po_number, i.product_id, p.product_name, i.quantity, i.unit_cost, "
                + "i.quantity_received "
                + "FROM purchase_order_items i JOIN products p ON p.product_id = i.product_id "
                + "WHERE i.po_number = ? ORDER BY i.po_item_id";
        List<PurchaseOrderItem> list = new ArrayList<PurchaseOrderItem>();
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, poNumber);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    PurchaseOrderItem item = new PurchaseOrderItem();
                    item.setPoItemId(rs.getInt("po_item_id"));
                    item.setPoNumber(rs.getString("po_number"));
                    item.setProductId(rs.getString("product_id"));
                    item.setProductName(rs.getString("product_name"));
                    item.setQuantity(rs.getInt("quantity"));
                    item.setUnitCost(rs.getBigDecimal("unit_cost"));
                    item.setQuantityReceived(rs.getInt("quantity_received"));
                    list.add(item);
                }
            }
        } catch (SQLException e) {
            throw new DaoException("Could not load the order lines.", e);
        }
        return list;
    }

    @Override
    public List<PurchaseOrder> findRecent(int limit) {
        String sql = SELECT_HEADER + "ORDER BY order_date DESC, po_number DESC LIMIT ?";
        List<PurchaseOrder> list = new ArrayList<PurchaseOrder>();
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, limit);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapHeader(rs));
                }
            }
        } catch (SQLException e) {
            throw new DaoException("Could not load the recent orders.", e);
        }
        return list;
    }

    @Override
    public Map<String, Integer> getStatusCounts() {
        // Start every status at 0, so statuses with no orders still appear. Each order is counted once.
        Map<String, Integer> counts = new LinkedHashMap<String, Integer>();
        counts.put(PurchaseOrder.DRAFT, 0);
        counts.put(PurchaseOrder.ORDERED, 0);
        counts.put(PurchaseOrder.PARTIALLY_RECEIVED, 0);
        counts.put(PurchaseOrder.RECEIVED, 0);
        counts.put(PurchaseOrder.CLOSED, 0);
        counts.put(PurchaseOrder.CANCELLED, 0);

        String sql = "SELECT status, COUNT(*) AS cnt FROM purchase_orders GROUP BY status";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                counts.put(rs.getString("status"), rs.getInt("cnt"));
            }
        } catch (SQLException e) {
            throw new DaoException("Could not count the purchase orders.", e);
        }
        return counts;
    }

    @Override
    public StatusChange findLastStatusChange(String poNumber) {
        String sql = "SELECT l.po_number, l.from_status, l.to_status, l.reason, l.changed_at, "
                + "CONCAT(e.first_name, ' ', e.last_name) AS changed_by_name "
                + "FROM purchase_order_status_log l LEFT JOIN employees e ON e.employee_id = l.changed_by "
                + "WHERE l.po_number = ? ORDER BY l.changed_at DESC, l.id DESC LIMIT 1";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, poNumber);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                StatusChange change = new StatusChange();
                change.setPoNumber(rs.getString("po_number"));
                change.setFromStatus(rs.getString("from_status"));
                change.setToStatus(rs.getString("to_status"));
                change.setChangedByName(rs.getString("changed_by_name"));
                change.setReason(rs.getString("reason"));
                change.setChangedAt(toDateTime(rs.getTimestamp("changed_at")));
                return change;
            }
        } catch (SQLException e) {
            throw new DaoException("Could not load the status history.", e);
        }
    }

    @Override
    public String peekNextPoNumber() {
        return peekId(poPrefix(LocalDate.now()), PO_DIGITS);
    }

    private PurchaseOrder mapHeader(ResultSet rs) throws SQLException {
        PurchaseOrder po = new PurchaseOrder();
        po.setPoNumber(rs.getString("po_number"));
        po.setSupplierId(rs.getString("supplier_id"));
        po.setSupplierName(rs.getString("supplier_name"));
        po.setOrderDate(rs.getDate("order_date").toLocalDate());
        Date expected = rs.getDate("expected_delivery");
        po.setExpectedDelivery(expected == null ? null : expected.toLocalDate());
        po.setStatus(rs.getString("status"));
        po.setTotalAmount(rs.getBigDecimal("total_amount"));
        po.setApprovedByName(rs.getString("approved_by_name"));
        po.setOrderedAt(toDateTime(rs.getTimestamp("ordered_at")));
        po.setApprovedAt(toDateTime(rs.getTimestamp("approved_at")));
        po.setClosedAt(toDateTime(rs.getTimestamp("closed_at")));
        po.setCancelledAt(toDateTime(rs.getTimestamp("cancelled_at")));
        po.setStatusReason(rs.getString("status_reason"));
        return po;
    }

    private static LocalDateTime toDateTime(Timestamp value) {
        return value == null ? null : value.toLocalDateTime();
    }
}
