package pawfectsupplyco.dao;

import java.util.List;
import pawfectsupplyco.model.Category;
import pawfectsupplyco.model.LookupItem;

/** SQL operations for the categories table. */
public interface CategoryDao {

    /** Inserts a new category, assigns its ID (CAT-00x) and returns it. */
    String insert(Category category);

    void update(Category category);

    /** Throws RecordInUseException when products still use this category. */
    void delete(String categoryId);

    /** Returns null when not found. */
    Category findById(String categoryId);

    List<Category> findAll();

    /** Matches the ID or the name. */
    List<Category> search(String keyword);

    /** The ID the next new category will probably get (display only). */
    String peekNextId();

    /** All categories as combo box items, sorted by name. */
    List<LookupItem> findLookup();
}
