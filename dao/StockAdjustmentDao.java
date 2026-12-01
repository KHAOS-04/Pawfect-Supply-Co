package pawfectsupplyco.dao;

import pawfectsupplyco.model.StockAdjustment;

/** Sub-module 3: Stock Adjustment (physical count). */
public interface StockAdjustmentDao {

    /**
     * Records one adjustment as ONE transaction: the adjustment row (system quantity,
     * counted quantity, signed difference), the corrected product stock and the stock card row.
     * Rejects it when the count equals the system quantity. Returns the adjustment ID (ADJ-2026-0001).
     */
    String recordAdjustment(StockAdjustment adjustment);
}
