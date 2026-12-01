package pawfectsupplyco.dao.impl;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.LocalDate;
import pawfectsupplyco.dao.StockIssuanceDao;
import pawfectsupplyco.model.StockIssuance;
import pawfectsupplyco.util.BusinessRuleException;
import pawfectsupplyco.util.DaoException;

public class StockIssuanceDaoImpl extends StockLedgerDao implements StockIssuanceDao {

    private static final int ID_DIGITS = 4;

    @Override
    public String recordIssuance(StockIssuance issuance) {
        Connection conn = null;
        try {
            conn = getConnection();
            beginTransaction(conn);

            // 1. Lock the product and read the stock INSIDE the transaction.
            //    This check is the real one: the number shown on screen may be out of date.
            LockedProduct product = lockProductStock(conn, issuance.getProductId());
            if (!"Active".equals(product.status)) {
                throw new BusinessRuleException(product.productName + " is Inactive and cannot be issued.");
            }
            if (issuance.getQuantity() <= 0) {
                throw new BusinessRuleException("Quantity must be greater than 0.", "quantity");
            }
            if (issuance.getQuantity() > product.currentStock) {
                throw new BusinessRuleException(product.currentStock == 0
                        ? product.productName + " is out of stock."
                        : "Only " + product.currentStock + " units available.", "quantity");
            }

            // 2. The issuance record.
            String issuanceId = generateId(conn, "SO-" + LocalDate.now().getYear(), ID_DIGITS);
            String sql = "INSERT INTO stock_issuances (issuance_id, product_id, quantity, reason, remarks, issued_by) "
                    + "VALUES (?, ?, ?, ?, ?, ?)";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, issuanceId);
                ps.setString(2, issuance.getProductId());
                ps.setInt(3, issuance.getQuantity());
                ps.setString(4, issuance.getReason());
                ps.setString(5, issuance.getRemarks());
                ps.setString(6, issuance.getIssuedBy());
                ps.executeUpdate();
            }

            // 3. Lower the stock and 4. write the stock card (negative change).
            int newStock = product.currentStock - issuance.getQuantity();
            updateProductStock(conn, issuance.getProductId(), newStock);
            insertMovement(conn, issuance.getProductId(), "Stock Out", product.currentStock,
                    -issuance.getQuantity(), fitReason(issuance.getReason()), issuance.getIssuedBy(),
                    "Stock Issuance", issuanceId);

            commit(conn);
            issuance.setIssuanceId(issuanceId);
            return issuanceId;
        } catch (SQLException e) {
            rollbackQuietly(conn);
            if (isMissingParent(e)) {
                throw new BusinessRuleException("The selected employee no longer exists.", "employee");
            }
            if (isCheckViolation(e)) {
                // Safety net: chk_products_stock refused a negative stock.
                throw new BusinessRuleException("Not enough stock for this issuance. Nothing was saved.", "quantity");
            }
            throw new DaoException("Could not record the stock-out. Nothing was saved.", e);
        } catch (RuntimeException e) {
            rollbackQuietly(conn);
            throw e;
        } finally {
            restoreAutoCommit(conn);
            closeQuietly(conn);
        }
    }
}
