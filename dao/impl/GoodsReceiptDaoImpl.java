package pawfectsupplyco.dao.impl;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import pawfectsupplyco.dao.GoodsReceiptDao;
import pawfectsupplyco.model.GoodsReceipt;
import pawfectsupplyco.model.GoodsReceiptItem;
import pawfectsupplyco.model.PurchaseOrder;
import pawfectsupplyco.util.BusinessRuleException;
import pawfectsupplyco.util.DaoException;

public class GoodsReceiptDaoImpl extends StockLedgerDao implements GoodsReceiptDao {

    private static final int ID_DIGITS = 4;

    @Override
    public String recordReceipt(GoodsReceipt receipt, List<GoodsReceiptItem> items) {
        Connection conn = null;
        try {
            conn = getConnection();
            beginTransaction(conn);

            // 1. Lock the PO and check its status inside the transaction.
            //    Only Ordered / Partially Received orders can receive goods.
            PurchaseOrder po = new PurchaseOrder();
            po.setStatus(lockPoStatus(conn, receipt.getPoNumber()));
            if (!po.canReceive()) {
                throw new BusinessRuleException("Deliveries can only be recorded for Ordered or Partially Received "
                        + "orders. " + receipt.getPoNumber() + " is " + po.getStatus() + ".");
            }

            // 2. The receipt header.
            String receiptId = generateId(conn, "GR-" + receipt.getReceiptDate().getYear(), ID_DIGITS);
            String headerSql = "INSERT INTO goods_receipts (receipt_id, po_number, receipt_date, receipt_reference, "
                    + "received_by) VALUES (?, ?, ?, ?, ?)";
            try (PreparedStatement ps = conn.prepareStatement(headerSql)) {
                ps.setString(1, receiptId);
                ps.setString(2, receipt.getPoNumber());
                ps.setDate(3, Date.valueOf(receipt.getReceiptDate()));
                ps.setString(4, receipt.getReceiptReference());
                ps.setString(5, receipt.getReceivedBy());
                ps.executeUpdate();
            }

            String reason = fitReason("Received on " + receipt.getPoNumber()
                    + " (Ref " + receipt.getReceiptReference() + ")");

            // 3. Each line: check remaining, save the item, raise PO received qty, raise stock, write the stock card.
            for (GoodsReceiptItem item : items) {
                int remaining = lockPoLineRemaining(conn, receipt.getPoNumber(), item.getPoItemId());
                if (item.getQuantityReceived() > remaining) {
                    throw new BusinessRuleException("Too many units of " + item.getProductName() + ": only "
                            + remaining + " remain to be received on this order.");
                }

                insertReceiptItem(conn, receiptId, item);
                addToPoLineReceived(conn, item.getPoItemId(), item.getQuantityReceived());

                LockedProduct product = lockProductStock(conn, item.getProductId());
                updateProductStock(conn, item.getProductId(), product.currentStock + item.getQuantityReceived());
                insertMovement(conn, item.getProductId(), "Stock In", product.currentStock,
                        item.getQuantityReceived(), reason, receipt.getReceivedBy(), "Goods Receipt", receiptId);
            }

            // 4. New PO status: Received when every line is complete, otherwise Partially Received.
            //    The status log gets a row only when the status really changed.
            updatePoStatusAfterReceiving(conn, receipt.getPoNumber());
            String newStatus = lockPoStatus(conn, receipt.getPoNumber());
            if (!newStatus.equals(po.getStatus())) {
                PurchaseOrderDaoImpl.insertStatusLog(conn, receipt.getPoNumber(), po.getStatus(), newStatus, null,
                        "Delivery " + receiptId + " recorded");
            }
            // 5. Safety net: read it back and make sure status and line quantities agree
            //    before committing. If they ever disagree, nothing is saved.
            verifyPoStatus(conn, receipt.getPoNumber());

            commit(conn);
            receipt.setReceiptId(receiptId);
            return receiptId;
        } catch (SQLException e) {
            rollbackQuietly(conn);
            if (isDuplicateKey(e, "uq_receipt_reference")) {
                throw new BusinessRuleException("Receipt reference \"" + receipt.getReceiptReference()
                        + "\" was already used for another delivery.", "reference");
            }
            if (isCheckViolation(e)) {
                // Safety net (e.g. chk_poi_received): the database refused an impossible quantity.
                throw new BusinessRuleException("The delivery quantities are not valid for this order. Nothing was saved.");
            }
            throw new DaoException("Could not record the delivery. Nothing was saved.", e);
        } catch (RuntimeException e) {
            rollbackQuietly(conn);   // e.g. BusinessRuleException thrown above: undo everything
            throw e;
        } finally {
            restoreAutoCommit(conn);
            closeQuietly(conn);
        }
    }

    private String lockPoStatus(Connection conn, String poNumber) throws SQLException {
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

    // Locks one PO line and returns how many units are still to be received.
    private int lockPoLineRemaining(Connection conn, String poNumber, int poItemId) throws SQLException {
        String sql = "SELECT quantity, quantity_received FROM purchase_order_items "
                + "WHERE po_item_id = ? AND po_number = ? FOR UPDATE";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, poItemId);
            ps.setString(2, poNumber);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new BusinessRuleException("An order line no longer belongs to " + poNumber + ".");
                }
                return rs.getInt("quantity") - rs.getInt("quantity_received");
            }
        }
    }

    private void insertReceiptItem(Connection conn, String receiptId, GoodsReceiptItem item) throws SQLException {
        String sql = "INSERT INTO goods_receipt_items (receipt_id, po_item_id, product_id, quantity_received) "
                + "VALUES (?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, receiptId);
            ps.setInt(2, item.getPoItemId());
            ps.setString(3, item.getProductId());
            ps.setInt(4, item.getQuantityReceived());
            ps.executeUpdate();
        }
    }

    private void addToPoLineReceived(Connection conn, int poItemId, int quantity) throws SQLException {
        String sql = "UPDATE purchase_order_items SET quantity_received = quantity_received + ? WHERE po_item_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, quantity);
            ps.setInt(2, poItemId);
            ps.executeUpdate();
        }
    }

    /**
     * Rule: a PO that has received anything is "Received" when every line is complete,
     * otherwise "Partially Received". Same check as the reconcile.sql PO status section.
     */
    private void verifyPoStatus(Connection conn, String poNumber) throws SQLException {
        String sql = "SELECT po.status, "
                + "CASE WHEN SUM(i.quantity_received < i.quantity) = 0 THEN 'Received' ELSE 'Partially Received' END "
                + "  AS lines_say "
                + "FROM purchase_orders po JOIN purchase_order_items i ON i.po_number = po.po_number "
                + "WHERE po.po_number = ? GROUP BY po.status "
                + "HAVING po.status <> lines_say";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, poNumber);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {   // a row = status and lines disagree
                    throw new DaoException("Purchase order status check failed for " + poNumber
                            + " (status " + rs.getString("status") + ", lines say " + rs.getString("lines_say")
                            + "). Nothing was saved.");
                }
            }
        }
    }

    private void updatePoStatusAfterReceiving(Connection conn, String poNumber) throws SQLException {
        String sql = "UPDATE purchase_orders SET status = CASE "
                + "WHEN EXISTS (SELECT 1 FROM purchase_order_items i "
                + "             WHERE i.po_number = ? AND i.quantity_received < i.quantity) "
                + "THEN 'Partially Received' ELSE 'Received' END "
                + "WHERE po_number = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, poNumber);
            ps.setString(2, poNumber);
            ps.executeUpdate();
        }
    }
}
