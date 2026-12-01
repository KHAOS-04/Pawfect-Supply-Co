package pawfectsupplyco.service;

import java.util.List;
import java.util.Map;
import pawfectsupplyco.dao.StockAdjustmentDao;
import pawfectsupplyco.dao.StockDao;
import pawfectsupplyco.dao.StockIssuanceDao;
import pawfectsupplyco.dao.impl.StockAdjustmentDaoImpl;
import pawfectsupplyco.dao.impl.StockDaoImpl;
import pawfectsupplyco.dao.impl.StockIssuanceDaoImpl;
import pawfectsupplyco.model.InventoryItem;
import pawfectsupplyco.model.StockAdjustment;
import pawfectsupplyco.model.StockIssuance;
import pawfectsupplyco.model.StockMovement;
import pawfectsupplyco.util.BusinessRuleException;
import pawfectsupplyco.util.Fmt;

/**
 * Stock screen logic:
 *  - Sub-module 2: Stock Issuance (stock-out) DECREASES stock
 *  - Sub-module 3: Stock Adjustment CORRECTS stock to the physical count
 */
public class InventoryService {

    public static final int REASON_MAX = 255;
    public static final int REMARKS_MAX = 255;

    private final StockDao stockDao = new StockDaoImpl();
    private final StockIssuanceDao stockIssuanceDao = new StockIssuanceDaoImpl();
    private final StockAdjustmentDao stockAdjustmentDao = new StockAdjustmentDaoImpl();

    // ------------------------------------------------------------------
    // Stock screen and Dashboard (read only)
    // ------------------------------------------------------------------

    /** Stock-on-hand list. null category / status = no filter; keyword = product ID or name. */
    public List<InventoryItem> getInventory(String categoryIdOrNull, String stockStatusOrNull, String keyword) {
        return stockDao.findInventory(categoryIdOrNull, stockStatusOrNull, keyword);
    }

    /** The stock card (movement history) of one product, newest first. */
    public List<StockMovement> getMovements(String productId) {
        if (productId == null) {
            throw new BusinessRuleException("Please select a product to view its movement history.");
        }
        return stockDao.findMovements(productId);
    }

    /** Dashboard KPI cards: number of products in total and per stock status. */
    public Map<String, Integer> getDashboardCounts() {
        return stockDao.getDashboardCounts();
    }

    /** Dashboard alerts: Active products that are Low or Out of Stock. */
    public List<InventoryItem> getLowStockAlerts(int limit) {
        return stockDao.findLowStock(limit);
    }

    /** Dashboard summary: units on hand per stock status. */
    public Map<String, Integer> getStockSummary() {
        return stockDao.getStatusSummary();
    }

    // ------------------------------------------------------------------
    // Transactions
    // ------------------------------------------------------------------

    /** Current stock for the live labels (Stock On Hand / System Quantity). 0 when no product is selected. */
    public int getAvailableStock(String productIdOrNull) {
        return productIdOrNull == null ? 0 : stockDao.getAvailableStock(productIdOrNull);
    }

    /**
     * Live preview for the adjustment dialog: counted - system, or null while the
     * typed count is not a valid whole number >= 0.
     */
    public Integer previewDifference(int systemQuantity, String countedText) {
        Integer counted = Fmt.parseWholeNumber(countedText);
        if (counted == null || counted < 0) {
            return null;
        }
        return counted - systemQuantity;
    }

    /** Validates and records a stock-out. Returns the issuance ID (SO-2026-0001). */
    public String recordStockOut(String productId, String quantityText, String reasonText,
                                 String employeeId, String remarksText) {
        StockIssuance issuance = new StockIssuance();
        issuance.setProductId(InputValidator.requiredChoice(productId, "product", "product"));
        // Quantity must be a whole number > 0. "Not more than available" is checked by the DAO
        // with the product row locked, so two users can never both take the last units.
        issuance.setQuantity(InputValidator.wholeNumber(quantityText, "Quantity to Release", 1, "quantity"));
        issuance.setReason(InputValidator.required(reasonText, "Reason", REASON_MAX, "reason"));
        issuance.setIssuedBy(InputValidator.requiredChoice(employeeId, "employee (Handled By)", "employee"));
        issuance.setRemarks(InputValidator.optional(remarksText, "Remarks", REMARKS_MAX, "remarks"));
        return stockIssuanceDao.recordIssuance(issuance);
    }

    /** Validates and records a physical-count adjustment. Returns the saved adjustment (with its difference). */
    public StockAdjustment recordAdjustment(String productId, String countedText, String reasonText, String employeeId) {
        StockAdjustment adjustment = new StockAdjustment();
        adjustment.setProductId(InputValidator.requiredChoice(productId, "product", "product"));
        adjustment.setCountedQuantity(InputValidator.wholeNumber(countedText, "Actual Counted Quantity", 0, "count"));
        // A reason is required so every correction can be explained later (audit trail).
        adjustment.setReason(InputValidator.required(reasonText, "Reason", REASON_MAX, "reason"));
        adjustment.setAdjustedBy(InputValidator.requiredChoice(employeeId, "employee (Handled By)", "employee"));
        // The DAO re-reads the system quantity inside the transaction and rejects "no difference".
        stockAdjustmentDao.recordAdjustment(adjustment);
        return adjustment;
    }
}
