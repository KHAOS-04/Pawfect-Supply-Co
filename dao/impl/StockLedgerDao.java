package pawfectsupplyco.dao.impl;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import pawfectsupplyco.dao.BaseDao;
import pawfectsupplyco.util.BusinessRuleException;

/**
 * Parent of the THREE inventory DAOs (GoodsReceiptDaoImpl, StockIssuanceDaoImpl,
 * StockAdjustmentDaoImpl). These are the only classes that change stock.
 *
 * Every stock change is the same three steps, always inside the caller's transaction:
 *   1. lockProductStock   - SELECT ... FOR UPDATE: other transactions on this product wait
 *   2. updateProductStock - write the new products.current_stock
 *   3. insertMovement     - write the stock card row with before / change / after
 * Because they share one transaction, products.current_stock and the stock card
 * can never disagree.
 */
abstract class StockLedgerDao extends BaseDao {

    /** Small holder for the locked product's data. */
    static class LockedProduct {
        String productId;
        String productName;
        String status;
        int currentStock;
    }

    /**
     * Locks the product row until commit/rollback and returns its current stock.
     * A second user doing a stock-out on the same product waits here, then reads the NEW stock,
     * so two issuances can never both take the last units.
     */
    protected static LockedProduct lockProductStock(Connection conn, String productId) throws SQLException {
        String sql = "SELECT product_id, product_name, status, current_stock FROM products "
                + "WHERE product_id = ? FOR UPDATE";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, productId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new BusinessRuleException("The selected product no longer exists.");
                }
                LockedProduct p = new LockedProduct();
                p.productId = rs.getString("product_id");
                p.productName = rs.getString("product_name");
                p.status = rs.getString("status");
                p.currentStock = rs.getInt("current_stock");
                return p;
            }
        }
    }

    protected static void updateProductStock(Connection conn, String productId, int newStock) throws SQLException {
        String sql = "UPDATE products SET current_stock = ? WHERE product_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, newStock);
            ps.setString(2, productId);
            ps.executeUpdate();
        }
    }

    /**
     * Writes one stock card row. movement_date is filled by the database (now).
     * The CHECK constraints make sure after = before + change and change is not 0.
     */
    protected static void insertMovement(Connection conn, String productId, String movementType,
                                         int before, int change, String reason, String employeeId,
                                         String sourceType, String sourceId) throws SQLException {
        String sql = "INSERT INTO stock_movements (product_id, movement_type, quantity_change, quantity_before, "
                + "quantity_after, reason, employee_id, source_type, source_id) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, productId);
            ps.setString(2, movementType);
            ps.setInt(3, change);
            ps.setInt(4, before);
            ps.setInt(5, before + change);
            ps.setString(6, reason);
            ps.setString(7, employeeId);
            ps.setString(8, sourceType);
            ps.setString(9, sourceId);
            ps.executeUpdate();
        }
    }

    /** Movement reasons are VARCHAR(255); long reasons are cut so the ledger insert never fails. */
    protected static String fitReason(String reason) {
        return reason.length() <= 255 ? reason : reason.substring(0, 255);
    }
}
