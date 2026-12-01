package pawfectsupplyco.model;

/**
 * One physical-count correction (stock_adjustments).
 * The user enters only the counted quantity; the system quantity and the
 * difference are filled in by the DAO inside the transaction.
 */
public class StockAdjustment {

    private String adjustmentId;   // ADJ-2026-0001
    private String productId;
    private int systemQuantity;    // stock in the system just before the adjustment
    private int countedQuantity;   // what the employee physically counted
    private int difference;        // counted - system (signed)
    private String reason;
    private String adjustedBy;     // employee ID

    public String getAdjustmentId() {
        return adjustmentId;
    }

    public void setAdjustmentId(String adjustmentId) {
        this.adjustmentId = adjustmentId;
    }

    public String getProductId() {
        return productId;
    }

    public void setProductId(String productId) {
        this.productId = productId;
    }

    public int getSystemQuantity() {
        return systemQuantity;
    }

    public void setSystemQuantity(int systemQuantity) {
        this.systemQuantity = systemQuantity;
    }

    public int getCountedQuantity() {
        return countedQuantity;
    }

    public void setCountedQuantity(int countedQuantity) {
        this.countedQuantity = countedQuantity;
    }

    public int getDifference() {
        return difference;
    }

    public void setDifference(int difference) {
        this.difference = difference;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    public String getAdjustedBy() {
        return adjustedBy;
    }

    public void setAdjustedBy(String adjustedBy) {
        this.adjustedBy = adjustedBy;
    }
}
