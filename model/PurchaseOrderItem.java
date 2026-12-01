package pawfectsupplyco.model;

import java.math.BigDecimal;

/** One line of a purchase order (purchase_order_items), plus the product name for display. */
public class PurchaseOrderItem {

    private int poItemId;           // 0 until saved
    private String poNumber;
    private String productId;
    private String productName;     // from products, read-only
    private int quantity;           // ordered
    private BigDecimal unitCost;
    private int quantityReceived;   // total received so far over all deliveries

    /** quantity x unit cost. */
    public BigDecimal getSubtotal() {
        return unitCost.multiply(BigDecimal.valueOf(quantity));
    }

    /** How many are still to be delivered. */
    public int getRemaining() {
        return quantity - quantityReceived;
    }

    public int getPoItemId() {
        return poItemId;
    }

    public void setPoItemId(int poItemId) {
        this.poItemId = poItemId;
    }

    public String getPoNumber() {
        return poNumber;
    }

    public void setPoNumber(String poNumber) {
        this.poNumber = poNumber;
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

    public int getQuantity() {
        return quantity;
    }

    public void setQuantity(int quantity) {
        this.quantity = quantity;
    }

    public BigDecimal getUnitCost() {
        return unitCost;
    }

    public void setUnitCost(BigDecimal unitCost) {
        this.unitCost = unitCost;
    }

    public int getQuantityReceived() {
        return quantityReceived;
    }

    public void setQuantityReceived(int quantityReceived) {
        this.quantityReceived = quantityReceived;
    }
}
