package pawfectsupplyco.model;

/** One line of a delivery: how many units of one PO line arrived (goods_receipt_items). */
public class GoodsReceiptItem {

    private int poItemId;           // which PO line this fulfils
    private String productId;
    private String productName;     // for messages only
    private int quantityReceived;   // "Receiving Now"

    public GoodsReceiptItem() {
    }

    public GoodsReceiptItem(int poItemId, String productId, String productName, int quantityReceived) {
        this.poItemId = poItemId;
        this.productId = productId;
        this.productName = productName;
        this.quantityReceived = quantityReceived;
    }

    public int getPoItemId() {
        return poItemId;
    }

    public void setPoItemId(int poItemId) {
        this.poItemId = poItemId;
    }

    public String getProductId() {
        return productId;
    }

    public void setProductId(String productId) {
        this.productId = productId;
    }

    public String getProductName() {
        return productName;
    }

    public void setProductName(String productName) {
        this.productName = productName;
    }

    public int getQuantityReceived() {
        return quantityReceived;
    }

    public void setQuantityReceived(int quantityReceived) {
        this.quantityReceived = quantityReceived;
    }
}
