package pawfectsupplyco.service;

import java.util.List;
import pawfectsupplyco.dao.CategoryDao;
import pawfectsupplyco.dao.impl.CategoryDaoImpl;
import pawfectsupplyco.model.Category;
import pawfectsupplyco.model.LookupItem;
import pawfectsupplyco.util.BusinessRuleException;

/** Validation and rules for categories. Used by CategoryDialog and the category combo boxes. */
public class CategoryService {

    public static final int NAME_MAX = 50;

    private final CategoryDao categoryDao = new CategoryDaoImpl();

    public List<Category> getAllCategories() {
        return categoryDao.findAll();
    }

    /** For combo boxes (product form, product filter, stock filter). */
    public List<LookupItem> getCategoryLookup() {
        return categoryDao.findLookup();
    }

    /** Adds a category and returns its new ID. The name must be unique (checked by the database, case-insensitive). */
    public String addCategory(String nameText) {
        String name = InputValidator.required(nameText, "Category Name", NAME_MAX, "name");
        return categoryDao.insert(new Category(null, name));
    }

    public void renameCategory(String categoryId, String nameText) {
        if (categoryId == null) {
            throw new BusinessRuleException("Please select a category to update.");
        }
        String name = InputValidator.required(nameText, "Category Name", NAME_MAX, "name");
        categoryDao.update(new Category(categoryId, name));
    }

    /** Fails with RecordInUseException when products still use the category. */
    public void deleteCategory(String categoryId) {
        if (categoryId == null) {
            throw new BusinessRuleException("Please select a category to delete.");
        }
        categoryDao.delete(categoryId);
    }
}
