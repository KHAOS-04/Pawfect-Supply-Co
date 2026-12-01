package pawfectsupplyco.dao.impl;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.LocalDate;
import pawfectsupplyco.dao.StockAdjustmentDao;
import pawfectsupplyco.model.StockAdjustment;
import pawfectsupplyco.util.BusinessRuleException;
import pawfectsupplyco.util.DaoException;

public class StockAdjustmentDaoImpl extends StockLedgerDao implements StockAdjustmentDao {

    private static final int ID_DIGITS = 4;

    @Override
    public String recordAdjustment(StockAdjustment adjustment) {
        Connection conn = null;
        try {
            conn = getConnection();
            beginTransaction(conn);

            // 1. Lock the product and RE-READ the system quantity inside the transaction,
            //    so the difference is computed from the real stock at this moment.
            LockedProduct product = lockProductStock(conn, adjustment.getProductId());
            int system = product.currentStock;
            int counted = adjustment.getCountedQuantity();
            if (counted < 0) {
                throw new BusinessRuleException("Actual counted quantity cannot be negative.", "count");
            }
            if (counted == system) {
                throw new BusinessRuleException("No difference to adjust. The system already shows "
                        + system + " units.", "count");
            }
            int difference = counted - system;   // + found extra stock, - stock missing

            // 2. The adjustment record.
            String adjustmentId = generateId(conn, "ADJ-" + LocalDate.now().getYear(), ID_DIGITS);
            String sql = "INSERT INTO stock_adjustments (adjustment_id, product_id, system_quantity, counted_quantity, "
                    + "difference, reason, adjusted_by) VALUES (?, ?, ?, ?, ?, ?, ?)";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, adjustmentId);
                ps.setString(2, adjustment.getProductId());
                ps.setInt(3, system);
                ps.setInt(4, counted);
                ps.setInt(5, difference);
                ps.setString(6, adjustment.getReason());
                ps.setString(7, adjustment.getAdjustedBy());
                ps.executeUpdate();
            }

            // 3. Stock becomes the counted quantity, and 4. the stock card records the signed difference.
            updateProductStock(conn, adjustment.getProductId(), counted);
            insertMovement(conn, adjustment.getProductId(), "Adjustment", system, difference,
                    fitReason(adjustment.getReason()), adjustment.getAdjustedBy(), "Stock Adjustment", adjustmentId);

            commit(conn);
            adjustment.setAdjustmentId(adjustmentId);
            adjustment.setSystemQuantity(system);
            adjustment.setDifference(difference);
            return adjustmentId;
        } catch (SQLException e) {
            rollbackQuietly(conn);
            if (isMissingParent(e)) {
                throw new BusinessRuleException("The selected employee no longer exists.", "employee");
            }
            throw new DaoException("Could not record the adjustment. Nothing was saved.", e);
        } catch (RuntimeException e) {
            rollbackQuietly(conn);
            throw e;
        } finally {
            restoreAutoCommit(conn);
            closeQuietly(conn);
        }
    }
}
