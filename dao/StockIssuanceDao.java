package pawfectsupplyco.dao;

import pawfectsupplyco.model.StockIssuance;

/** Sub-module 2: Stock Issuance (stock-out). */
public interface StockIssuanceDao {

    /**
     * Records one stock-out as ONE transaction: the issuance row, the lower product stock
     * and the stock card row. Rejects the issuance if it is more than the available stock.
     * Returns the issuance ID (SO-2026-0001).
     */
    String recordIssuance(StockIssuance issuance);
}
