package pawfectsupplyco.service;

import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import pawfectsupplyco.FormHelper;
import pawfectsupplyco.StockAdjustmentDialog;
import pawfectsupplyco.model.StockAdjustment;
import pawfectsupplyco.util.Fmt;

/** Screen service for StockAdjustmentDialog: record one physical-count correction. */
public class StockAdjustmentDialogService {

    private final StockAdjustmentDialog view;
    private final InventoryService inventoryService = new InventoryService();
    private final ProductService productService = new ProductService();
    private final EmployeeService employeeService = new EmployeeService();
    private int systemQuantity = 0;
    private boolean saved = false;

    public StockAdjustmentDialogService(StockAdjustmentDialog view) {
        this.view = view;
    }

    public void init() {
        view.btnSaveAdjustment.addActionListener(e -> onSave());
        view.btnCancelStockTransaction.addActionListener(e -> view.dispose());
        // Only Active products and Active employees can be used in a transaction.
        try {
            FormHelper.fillCombo(view.cmbStockProduct, productService.getActiveProductLookup());
            FormHelper.fillCombo(view.cmbStockEmployee, employeeService.getActiveEmployeeLookup());
        } catch (Exception ex) {
            FormHelper.showError(view, ex, "Stock Adjustment");
        }
        // Live labels: picking a product shows the system quantity,
        // typing the count shows the signed difference (+3 / -2).
        view.cmbStockProduct.addActionListener(e -> showSystemQuantity());
        view.txtActualCount.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) {
                showDifference();
            }

            public void removeUpdate(DocumentEvent e) {
                showDifference();
            }

            public void changedUpdate(DocumentEvent e) {
                showDifference();
            }
        });
        showSystemQuantity();
    }

    /** True only after the adjustment was recorded. */
    public boolean isSaved() {
        return saved;
    }

    /** Pre-selects a product (e.g. the one selected on the Stock screen). */
    public void selectProduct(String productId) {
        FormHelper.selectById(view.cmbStockProduct, productId);
    }

    // Updates lblSystemQuantity for the selected product, then the difference.
    private void showSystemQuantity() {
        try {
            systemQuantity = inventoryService.getAvailableStock(FormHelper.selectedId(view.cmbStockProduct));
        } catch (Exception ex) {
            systemQuantity = 0;
            FormHelper.showError(view, ex, "Stock Adjustment");
        }
        view.lblSystemQuantity.setText(String.valueOf(systemQuantity));
        showDifference();
    }

    // Updates lblAdjustmentDifference: counted - system, or 0 while the count is not valid.
    private void showDifference() {
        Integer difference = inventoryService.previewDifference(systemQuantity, view.txtActualCount.getText());
        view.lblAdjustmentDifference.setText(difference == null ? "0" : Fmt.signed(difference));
    }

    private void onSave() {
        if (!FormHelper.confirm(view, "Record this adjustment? Stock will be set to the counted quantity.")) {
            return;
        }
        try {
            StockAdjustment adj = inventoryService.recordAdjustment(
                    FormHelper.selectedId(view.cmbStockProduct),
                    view.txtActualCount.getText(),
                    view.txtStockReason.getText(),
                    FormHelper.selectedId(view.cmbStockEmployee));
            saved = true;
            FormHelper.info(view, "Adjustment " + adj.getAdjustmentId() + " was recorded ("
                    + Fmt.signed(adj.getDifference()) + "). Stock is now " + adj.getCountedQuantity() + ".");
            view.dispose();
        } catch (Exception ex) {
            FormHelper.showError(view, ex, "Cannot Record Adjustment");
            showSystemQuantity();   // the stock may have changed (another user)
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
            case "count":    view.txtActualCount.requestFocusInWindow(); break;
            case "reason":   view.txtStockReason.requestFocusInWindow(); break;
            case "employee": view.cmbStockEmployee.requestFocusInWindow(); break;
            default:         break;
        }
    }
}
