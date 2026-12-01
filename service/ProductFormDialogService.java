package pawfectsupplyco.service;

import pawfectsupplyco.FormHelper;
import pawfectsupplyco.ProductFormDialog;
import pawfectsupplyco.model.LookupItem;
import pawfectsupplyco.model.Product;

/** Screen service for ProductFormDialog: add or edit one product. */
public class ProductFormDialogService {

    private final ProductFormDialog view;
    private final ProductService productService = new ProductService();
    private final CategoryService categoryService = new CategoryService();
    private final SupplierService supplierService = new SupplierService();
    private String editingProductId = null;   // null = adding a new product
    private boolean saved = false;
    private String savedId = null;

    public ProductFormDialogService(ProductFormDialog view) {
        this.view = view;
    }

    /** Add mode by default: fill the category and supplier lists and show the next product ID. */
    public void init() {
        view.btnSaveProduct.addActionListener(e -> onSave());
        view.btnCancelProduct.addActionListener(e -> view.dispose());
        try {
            FormHelper.fillCombo(view.cmbProductCategory, categoryService.getCategoryLookup());
            FormHelper.fillCombo(view.cmbProductSupplier, supplierService.getActiveSupplierLookup());   // Active only
            view.txtProductID.setText(productService.peekNextProductId());
        } catch (Exception ex) {
            FormHelper.showError(view, ex, "Product Details");
        }
        view.lblCurrentStock.setText("0");   // a new product always starts with 0 stock
    }

    /** Edit mode: shows an existing product in the form. */
    public void loadProduct(Product p) {
        editingProductId = p.getProductId();
        view.txtProductID.setText(p.getProductId());
        view.txtProductName.setText(p.getProductName());
        FormHelper.selectById(view.cmbProductCategory, p.getCategoryId());
        // The supplier combo lists Active suppliers. If this product's supplier became
        // Inactive later, add it anyway so the product can still be saved unchanged.
        FormHelper.selectById(view.cmbProductSupplier, p.getSupplierId());
        if (FormHelper.selectedId(view.cmbProductSupplier) == null) {
            FormHelper.addItem(view.cmbProductSupplier,
                    new LookupItem(p.getSupplierId(), p.getSupplierName() + " (Inactive)"));
            FormHelper.selectById(view.cmbProductSupplier, p.getSupplierId());
        }
        view.txtProductDescription.setText(p.getDescription() == null ? "" : p.getDescription());
        view.txtBasePrice.setText(p.getBasePrice().toPlainString());
        view.txtExpiryDate.setText(p.getExpiryDate() == null ? "" : p.getExpiryDate().toString());
        view.txtSellingPrice.setText(p.getSellingPrice().toPlainString());
        view.txtReorderLevel.setText(String.valueOf(p.getReorderLevel()));
        view.cmbProductStatus.setSelectedItem(p.getStatus());
        // Read-only: stock changes only through receiving, stock-out and adjustment.
        view.lblCurrentStock.setText(String.valueOf(p.getCurrentStock()));
    }

    /** True only after a successful save. */
    public boolean isSaved() {
        return saved;
    }

    /** The ID of the saved product (null if not saved). */
    public String getSavedId() {
        return savedId;
    }

    private void onSave() {
        try {
            // The business service trims, validates and saves; it throws BusinessRuleException on bad input.
            String id = productService.saveProduct(
                    editingProductId,
                    view.txtProductName.getText(),
                    FormHelper.selectedId(view.cmbProductCategory),
                    FormHelper.selectedId(view.cmbProductSupplier),
                    view.txtProductDescription.getText(),
                    view.txtBasePrice.getText(),
                    view.txtSellingPrice.getText(),
                    view.txtReorderLevel.getText(),
                    view.txtExpiryDate.getText(),
                    String.valueOf(view.cmbProductStatus.getSelectedItem()));
            saved = true;
            savedId = id;
            FormHelper.info(view, "Product " + id + " was saved.");
            view.dispose();
        } catch (Exception ex) {
            FormHelper.showError(view, ex, "Cannot Save Product");
            focusField(FormHelper.fieldOf(ex));
        }
    }

    // Puts the cursor in the field named by a validation error.
    private void focusField(String field) {
        if (field == null) {
            return;
        }
        switch (field) {
            case "name":        view.txtProductName.requestFocusInWindow(); break;
            case "category":    view.cmbProductCategory.requestFocusInWindow(); break;
            case "supplier":    view.cmbProductSupplier.requestFocusInWindow(); break;
            case "description": view.txtProductDescription.requestFocusInWindow(); break;
            case "basePrice":   view.txtBasePrice.requestFocusInWindow(); break;
            case "expiry":      view.txtExpiryDate.requestFocusInWindow(); break;
            case "price":       view.txtSellingPrice.requestFocusInWindow(); break;
            case "reorder":     view.txtReorderLevel.requestFocusInWindow(); break;
            case "status":      view.cmbProductStatus.requestFocusInWindow(); break;
            default:            break;
        }
    }
}
