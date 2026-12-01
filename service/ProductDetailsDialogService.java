package pawfectsupplyco.service;

import pawfectsupplyco.ProductDetailsDialog;
import pawfectsupplyco.model.InventoryItem;
import pawfectsupplyco.model.Product;
import pawfectsupplyco.util.Fmt;

/** Screen service for ProductDetailsDialog: shows every detail of one product, read-only. */
public class ProductDetailsDialogService {

    private final ProductDetailsDialog view;
    private final ProductService productService = new ProductService();
    private final InventoryService inventoryService = new InventoryService();

    public ProductDetailsDialogService(ProductDetailsDialog view) {
        this.view = view;
    }

    public void init() {
        view.btnCloseProductDetails.addActionListener(e -> view.dispose());
    }

    /** Fills the twelve value labels. */
    public void loadProduct(Product p) {
        view.lblDetailProductID.setText(p.getProductId());
        view.lblDetailProductName.setText(p.getProductName());
        view.lblDetailCategory.setText(p.getCategoryName());
        view.lblDetailSupplier.setText(p.getSupplierName() + " - " + p.getSupplierContactPerson() + ", "
                + p.getSupplierContactNumber()
                + (SupplierService.INACTIVE.equals(p.getSupplierStatus()) ? " (Inactive)" : ""));
        view.lblDetailProductStatus.setText(p.getStatus());
        view.lblDetailBasePrice.setText("PHP " + Fmt.money(p.getBasePrice()));
        view.lblDetailSellingPrice.setText("PHP " + Fmt.money(p.getSellingPrice()));
        view.lblDetailCurrentStock.setText(String.valueOf(p.getCurrentStock()));
        view.lblDetailReorderLevel.setText(String.valueOf(p.getReorderLevel()));
        view.lblDetailStockStatus.setText(stockStatusOf(p));
        // Expiry Date only applies to some products; a past date is flagged.
        if (p.getExpiryDate() == null) {
            view.lblDetailExpiryDate.setText("Not applicable");
        } else {
            view.lblDetailExpiryDate.setText(Fmt.date(p.getExpiryDate())
                    + (productService.isExpired(p) ? " (Expired)" : ""));
        }
        view.lblDetailDescription.setText(p.getDescription() == null ? "No description" : p.getDescription());
        // Long texts end with "..." in the label; the tooltip shows them in full.
        view.lblDetailSupplier.setToolTipText(view.lblDetailSupplier.getText());
        view.lblDetailDescription.setToolTipText(view.lblDetailDescription.getText());
    }

    // Stock status comes from the same view the Stock screen uses, so both always agree.
    private String stockStatusOf(Product p) {
        for (InventoryItem item : inventoryService.getInventory(null, null, p.getProductId())) {
            if (item.getProductId().equals(p.getProductId())) {
                return item.getStockStatus();
            }
        }
        return "";
    }
}
