package pawfectsupplyco.dao;

import java.util.List;
import pawfectsupplyco.model.GoodsReceipt;
import pawfectsupplyco.model.GoodsReceiptItem;

/** Sub-module 1: Goods Receiving. */
public interface GoodsReceiptDao {

    /**
     * Records one delivery as ONE transaction: the receipt and its items, the PO line
     * received quantities, the product stock, the stock card rows and the new PO status.
     * Any failure rolls everything back. Returns the receipt ID (GR-2026-0001).
     */
    String recordReceipt(GoodsReceipt receipt, List<GoodsReceiptItem> items);
}
