package pawfectsupplyco.model;

/** One row of the stock-on-hand list (from the v_inventory_status view). */
public class InventoryItem {

    // Stock status is DERIVED from the numbers, never stored.
    public static final String IN_STOCK = "In Stock";
    public static final String LOW_STOCK = "Low Stock";
    public static final String OUT_OF_STOCK = "Out of Stock";

    private String productId;
    private String productName;
    private String categoryName;
    private int currentStock;
    private int reorderLevel;
    private String stockStatus;     // In Stock / Low Stock / Out of Stock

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

    public String getCategoryName() {
        return categoryName;
    }

    public void setCategoryName(String categoryName) {
        this.categoryName = categoryName;
    }

    public int getCurrentStock() {
        return currentStock;
    }

    public void setCurrentStock(int currentStock) {
        this.currentStock = currentStock;
    }

    public int getReorderLevel() {
        return reorderLevel;
    }

    public void setReorderLevel(int reorderLevel) {
        this.reorderLevel = reorderLevel;
    }

    public String getStockStatus() {
        return stockStatus;
    }

    public void setStockStatus(String stockStatus) {
        this.stockStatus = stockStatus;
    }
}
