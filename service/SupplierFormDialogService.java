package pawfectsupplyco.service;

import pawfectsupplyco.FormHelper;
import pawfectsupplyco.SupplierFormDialog;
import pawfectsupplyco.model.Supplier;

/** Screen service for SupplierFormDialog: add or edit one supplier. */
public class SupplierFormDialogService {

    private final SupplierFormDialog view;
    private final SupplierService supplierService = new SupplierService();
    private String editingSupplierId = null;   // null = adding a new supplier
    private boolean saved = false;
    private String savedId = null;

    public SupplierFormDialogService(SupplierFormDialog view) {
        this.view = view;
    }

    /** Add mode by default: show the next supplier ID; a new supplier starts Active. */
    public void init() {
        view.btnSaveSupplier.addActionListener(e -> onSave());
        view.btnCancelSupplier.addActionListener(e -> view.dispose());
        view.cmbSupplierStatus.setSelectedItem(SupplierService.ACTIVE);
        try {
            view.txtSupplierID.setText(supplierService.peekNextSupplierId());
        } catch (Exception ex) {
            FormHelper.showError(view, ex, "Supplier Details");
        }
    }

    /** Edit mode: shows an existing supplier in the form. */
    public void loadSupplier(Supplier s) {
        editingSupplierId = s.getSupplierId();
        view.txtSupplierID.setText(s.getSupplierId());
        view.txtSupplierName.setText(s.getSupplierName());
        view.txtContactPerson.setText(s.getContactPerson() == null ? "" : s.getContactPerson());
        view.txtContactNumber.setText(s.getContactNumber() == null ? "" : s.getContactNumber());
        view.txtSupplierEmail.setText(s.getEmail() == null ? "" : s.getEmail());
        view.txtSupplierAddress.setText(s.getAddress() == null ? "" : s.getAddress());
        view.cmbSupplierStatus.setSelectedItem(s.getStatus());
    }

    /** True only after a successful save. */
    public boolean isSaved() {
        return saved;
    }

    public String getSavedId() {
        return savedId;
    }

    private void onSave() {
        try {
            String id = supplierService.saveSupplier(
                    editingSupplierId,
                    view.txtSupplierName.getText(),
                    view.txtContactPerson.getText(),
                    view.txtContactNumber.getText(),
                    view.txtSupplierEmail.getText(),
                    view.txtSupplierAddress.getText(),
                    String.valueOf(view.cmbSupplierStatus.getSelectedItem()));
            saved = true;
            savedId = id;
            FormHelper.info(view, "Supplier " + id + " was saved.");
            view.dispose();
        } catch (Exception ex) {
            FormHelper.showError(view, ex, "Cannot Save Supplier");
            focusField(FormHelper.fieldOf(ex));
        }
    }

    // Puts the cursor in the field named by a validation error.
    private void focusField(String field) {
        if (field == null) {
            return;
        }
        switch (field) {
            case "name":          view.txtSupplierName.requestFocusInWindow(); break;
            case "contactPerson": view.txtContactPerson.requestFocusInWindow(); break;
            case "contactNumber": view.txtContactNumber.requestFocusInWindow(); break;
            case "email":         view.txtSupplierEmail.requestFocusInWindow(); break;
            case "address":       view.txtSupplierAddress.requestFocusInWindow(); break;
            case "status":        view.cmbSupplierStatus.requestFocusInWindow(); break;
            default:              break;
        }
    }
}
