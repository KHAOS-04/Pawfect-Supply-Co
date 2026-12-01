package pawfectsupplyco.service;

import java.util.List;
import pawfectsupplyco.dao.ProductDao;
import pawfectsupplyco.dao.SupplierDao;
import pawfectsupplyco.dao.impl.ProductDaoImpl;
import pawfectsupplyco.dao.impl.SupplierDaoImpl;
import pawfectsupplyco.model.LookupItem;
import pawfectsupplyco.model.Product;
import pawfectsupplyco.model.Supplier;
import pawfectsupplyco.util.BusinessRuleException;
import pawfectsupplyco.util.Fmt;

/**
 * Validation and rules for products. Stock is never changed here.
 *  - Base Price (cost) is required, and Selling Price must be at least the Base Price.
 *  - Every product has a main supplier, chosen from Active suppliers.
 *  - Expiry Date is optional (only for products that expire).
 */
public class ProductService {

    public static final int NAME_MAX = 100;
    public static final int DESCRIPTION_MAX = 255;

    private final ProductDao productDao = new ProductDaoImpl();
    private final SupplierDao supplierDao = new SupplierDaoImpl();

    /** Search by ID or name; categoryIdOrNull = null means all categories. */
    public List<Product> searchProducts(String keyword, String categoryIdOrNull) {
        return productDao.search(keyword, categoryIdOrNull);
    }

    /** Loads one product for editing. */
    public Product getProduct(String productId) {
        Product p = productDao.findById(productId);
        if (p == null) {
            throw new BusinessRuleException("This product no longer exists. The list will be refreshed.");
        }
        return p;
    }

    public String peekNextProductId() {
        return productDao.peekNextId();
    }

    /** Active products only, for PO, stock-out, adjustment and report combo boxes. */
    public List<LookupItem> getActiveProductLookup() {
        return productDao.findLookup();
    }

    /**
     * Validates the form text and saves the product.
     * productId = null means a NEW product; otherwise the existing one is updated.
     * Returns the product ID.
     */
    public String saveProduct(String productId, String nameText, String categoryId, String supplierId,
                              String descriptionText, String basePriceText, String priceText,
                              String reorderText, String expiryText, String statusText) {
        Product p = new Product();
        p.setProductId(productId);
        p.setProductName(InputValidator.required(nameText, "Product Name", NAME_MAX, "name"));
        p.setCategoryId(InputValidator.requiredChoice(categoryId, "category", "category"));
        p.setSupplierId(InputValidator.requiredChoice(supplierId, "supplier", "supplier"));
        p.setDescription(InputValidator.optional(descriptionText, "Description", DESCRIPTION_MAX, "description"));
        p.setBasePrice(InputValidator.money(basePriceText, "Base Price", "basePrice"));
        p.setSellingPrice(InputValidator.money(priceText, "Selling Price", "price"));
        // Never sell below cost.
        if (p.getSellingPrice().compareTo(p.getBasePrice()) < 0) {
            throw new BusinessRuleException("Selling Price (PHP " + Fmt.money(p.getSellingPrice())
                    + ") cannot be lower than the Base Price (PHP " + Fmt.money(p.getBasePrice()) + ").", "price");
        }
        p.setReorderLevel(InputValidator.wholeNumber(reorderText, "Reorder Level", 0, "reorder"));
        // Expiry date only applies to some products (food, medicine); a past date is allowed (expired stock).
        p.setExpiryDate(InputValidator.optionalDate(expiryText, "Expiry Date", "expiry"));
        p.setStatus(InputValidator.oneOf(statusText, "status", "status", "Active", "Inactive"));
        checkSupplierAllowed(productId, p.getSupplierId());

        if (productId == null) {
            return productDao.insert(p);   // new products always start with 0 stock
        }
        productDao.update(p);              // stock is not touched by an edit
        return productId;
    }

    /**
     * Only Active suppliers may be chosen. Exception: an existing product may keep the
     * supplier it already has even if that supplier became Inactive later, so it can still be saved.
     */
    private void checkSupplierAllowed(String productId, String supplierId) {
        Supplier supplier = supplierDao.findById(supplierId);
        if (supplier == null) {
            throw new BusinessRuleException("The selected supplier no longer exists.", "supplier");
        }
        if (SupplierService.ACTIVE.equals(supplier.getStatus())) {
            return;
        }
        boolean keepsOwnSupplier = productId != null && supplierId.equals(getProduct(productId).getSupplierId());
        if (!keepsOwnSupplier) {
            throw new BusinessRuleException(supplier.getSupplierName()
                    + " is Inactive. Please choose an Active supplier.", "supplier");
        }
    }

    /** True when the product has an expiry date and that date is before today. */
    public boolean isExpired(Product p) {
        return p.getExpiryDate() != null && p.getExpiryDate().isBefore(java.time.LocalDate.now());
    }

    /** Fails with RecordInUseException when the product has purchase or stock history. */
    public void deleteProduct(String productId) {
        if (productId == null) {
            throw new BusinessRuleException("Please select a product to delete.");
        }
        productDao.delete(productId);
    }
}
