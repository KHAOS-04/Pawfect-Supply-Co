package pawfectsupplyco.service;

import pawfectsupplyco.FormHelper;
import pawfectsupplyco.StockOutDialog;

/** Screen service for StockOutDialog: record one stock issuance (stock decreases). */
public class StockOutDialogService {

    private final StockOutDialog view;
    private final InventoryService inventoryService = new InventoryService();
    private final ProductService productService = new ProductService();
    private final EmployeeService employeeService = new EmployeeService();
    private boolean saved = false;

    public StockOutDialogService(StockOutDialog view) {
        this.view = view;
    }

    public void init() {
        view.btnSaveStockOut.addActionListener(e -> onSave());
        view.btnCancelStockTransaction.addActionListener(e -> view.dispose());
        // Only Active products and Active employees can be used in a transaction.
        try {
            FormHelper.fillCombo(view.cmbStockProduct, productService.getActiveProductLookup());
            FormHelper.fillCombo(view.cmbStockEmployee, employeeService.getActiveEmployeeLookup());
        } catch (Exception ex) {
            FormHelper.showError(view, ex, "Stock-Out");
        }
        // Live label: picking a product shows its stock on hand.
        view.cmbStockProduct.addActionListener(e -> showStockOnHand());
        showStockOnHand();
    }

    /** True only after the stock-out was recorded. */
    public boolean isSaved() {
        return saved;
    }

    /** Pre-selects a product (e.g. the one selected on the Stock screen). */
    public void selectProduct(String productId) {
        FormHelper.selectById(view.cmbStockProduct, productId);
    }

    // Updates lblStockOnHand for the selected product (0 when none is selected).
    private void showStockOnHand() {
        try {
            view.lblStockOnHand.setText(String.valueOf(
                    inventoryService.getAvailableStock(FormHelper.selectedId(view.cmbStockProduct))));
        } catch (Exception ex) {
            view.lblStockOnHand.setText("0");
            FormHelper.showError(view, ex, "Stock-Out");
        }
    }

    private void onSave() {
        if (!FormHelper.confirm(view, "Record this stock-out? Stock will decrease.")) {
            return;
        }
        try {
            String issuanceId = inventoryService.recordStockOut(
                    FormHelper.selectedId(view.cmbStockProduct),
                    view.txtStockQuantity.getText(),
                    view.txtStockReason.getText(),
                    FormHelper.selectedId(view.cmbStockEmployee),
                    view.txtStockRemarks.getText());
            saved = true;
            FormHelper.info(view, "Stock-out " + issuanceId + " was recorded.");
            view.dispose();
        } catch (Exception ex) {
            FormHelper.showError(view, ex, "Cannot Record Stock-Out");
            showStockOnHand();   // the stock may have changed (another user)
            focusField(FormHelper.fieldOf(ex));
        }
    }

    // Puts the cursor in the field named by a validation error.
    private void focusField(String field) {
        if (field == null) {
            return;
        }
        switch (field) {
            case "product":  view.cmbStockProduct.requestFocusInWindow(); break;
            case "quantity": view.txtStockQuantity.requestFocusInWindow(); break;
            case "reason":   view.txtStockReason.requestFocusInWindow(); break;
            case "employee": view.cmbStockEmployee.requestFocusInWindow(); break;
            case "remarks":  view.txtStockRemarks.requestFocusInWindow(); break;
            default:         break;
        }
    }
}
