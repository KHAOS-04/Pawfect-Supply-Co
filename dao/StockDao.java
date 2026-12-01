package pawfectsupplyco.dao;

import java.util.List;
import java.util.Map;
import pawfectsupplyco.model.InventoryItem;
import pawfectsupplyco.model.StockMovement;

/** Read-only stock queries (Stock screen, Dashboard, live labels). Never changes stock. */
public interface StockDao {

    /**
     * Stock-on-hand list. categoryIdOrNull / statusOrNull = null means no filter;
     * keyword matches the product ID or name.
     */
    List<InventoryItem> findInventory(String categoryIdOrNull, String statusOrNull, String keyword);

    /** The current stock of one product (0 if the product does not exist). */
    int getAvailableStock(String productId);

    /** The stock card of one product, newest first. */
    List<StockMovement> findMovements(String productId);

    /** Number of PRODUCTS: keys "Total", "In Stock", "Low Stock", "Out of Stock". */
    Map<String, Integer> getDashboardCounts();

    /** Active products that are Low Stock or Out of Stock, the emptiest first. */
    List<InventoryItem> findLowStock(int limit);

    /** UNITS on hand per stock status: keys "In Stock", "Low Stock", "Out of Stock". */
    Map<String, Integer> getStatusSummary();
}
