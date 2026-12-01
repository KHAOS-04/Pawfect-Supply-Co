package pawfectsupplyco.service;

import pawfectsupplyco.EmployeeFormDialog;
import pawfectsupplyco.FormHelper;
import pawfectsupplyco.model.Employee;

/** Screen service for EmployeeFormDialog: add or edit one employee. */
public class EmployeeFormDialogService {

    private final EmployeeFormDialog view;
    private final EmployeeService employeeService = new EmployeeService();
    private String editingEmployeeId = null;   // null = adding a new employee
    private boolean saved = false;
    private String savedId = null;

    public EmployeeFormDialogService(EmployeeFormDialog view) {
        this.view = view;
    }

    /** Add mode by default: show the next employee ID. */
    public void init() {
        view.btnSaveEmployee.addActionListener(e -> onSave());
        view.btnCancelEmployee.addActionListener(e -> view.dispose());
        try {
            view.txtEmployeeID.setText(employeeService.peekNextEmployeeId());
        } catch (Exception ex) {
            FormHelper.showError(view, ex, "Employee Details");
        }
    }

    /** Edit mode: shows an existing employee in the form. */
    public void loadEmployee(Employee e) {
        editingEmployeeId = e.getEmployeeId();
        view.txtEmployeeID.setText(e.getEmployeeId());
        view.txtEmployeeFirstName.setText(e.getFirstName());
        view.txtEmployeeLastName.setText(e.getLastName());
        view.txtEmployeeContact.setText(e.getContactNo() == null ? "" : e.getContactNo());
        view.txtEmployeeEmail.setText(e.getEmail() == null ? "" : e.getEmail());
        view.cmbEmployeeRole.setSelectedItem(e.getRole());
        view.cmbEmployeeStatus.setSelectedItem(e.getStatus());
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
            String id = employeeService.saveEmployee(
                    editingEmployeeId,
                    view.txtEmployeeFirstName.getText(),
                    view.txtEmployeeLastName.getText(),
                    String.valueOf(view.cmbEmployeeRole.getSelectedItem()),
                    view.txtEmployeeContact.getText(),
                    view.txtEmployeeEmail.getText(),
                    String.valueOf(view.cmbEmployeeStatus.getSelectedItem()));
            saved = true;
            savedId = id;
            FormHelper.info(view, "Employee " + id + " was saved.");
            view.dispose();
        } catch (Exception ex) {
            FormHelper.showError(view, ex, "Cannot Save Employee");
            focusField(FormHelper.fieldOf(ex));
        }
    }

    // Puts the cursor in the field named by a validation error.
    private void focusField(String field) {
        if (field == null) {
            return;
        }
        switch (field) {
            case "firstName": view.txtEmployeeFirstName.requestFocusInWindow(); break;
            case "lastName":  view.txtEmployeeLastName.requestFocusInWindow(); break;
            case "contact":   view.txtEmployeeContact.requestFocusInWindow(); break;
            case "email":     view.txtEmployeeEmail.requestFocusInWindow(); break;
            case "role":      view.cmbEmployeeRole.requestFocusInWindow(); break;
            case "status":    view.cmbEmployeeStatus.requestFocusInWindow(); break;
            default:          break;
        }
    }
}
