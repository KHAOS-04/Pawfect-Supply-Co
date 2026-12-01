package pawfectsupplyco.dao;

import java.util.List;
import pawfectsupplyco.model.LookupItem;
import pawfectsupplyco.model.Product;

/** SQL operations for the products table. current_stock is never written here. */
public interface ProductDao {

    /** Inserts a new product with stock 0, assigns its ID (PRD-00x) and returns it. */
    String insert(Product product);

    /** Updates everything except current_stock. */
    void update(Product product);

    /** Throws RecordInUseException when the product has orders or stock history. */
    void delete(String productId);

    /** Returns null when not found. */
    Product findById(String productId);

    List<Product> findAll();

    /** Matches the ID or name; categoryIdOrNull = null means all categories. */
    List<Product> search(String keyword, String categoryIdOrNull);

    String peekNextId();

    /** ACTIVE products only, for transaction combo boxes. */
    List<LookupItem> findLookup();
}
