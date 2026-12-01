package pawfectsupplyco.service;

import java.util.List;
import javax.swing.JOptionPane;
import javax.swing.table.DefaultTableModel;
import pawfectsupplyco.EmployeeFormDialog;
import pawfectsupplyco.EmployeeRegistryPanel;
import pawfectsupplyco.FormHelper;
import pawfectsupplyco.Refreshable;
import pawfectsupplyco.model.Employee;

/** Screen service for EmployeeRegistryPanel: employee list, search, add, edit, delete. */
public class EmployeeRegistryPanelService implements Refreshable {

    private final EmployeeRegistryPanel view;
    private final EmployeeService employeeService = new EmployeeService();

    public EmployeeRegistryPanelService(EmployeeRegistryPanel view) {
        this.view = view;
    }

    public void init() {
        view.btnAddEmployee.addActionListener(e -> onAdd());
        view.btnEditEmployee.addActionListener(e -> onEdit());
        view.btnDeleteEmployee.addActionListener(e -> onDelete());
        view.btnSearchEmployee.addActionListener(e -> loadEmployees());   // ID, first, last or full name
        view.txtSearchEmployee.addActionListener(e -> view.btnSearchEmployee.doClick());   // Enter searches
        refreshData();
    }

    /** Called when the screen opens: reload the list (keeps the current search text). */
    @Override
    public void refreshData() {
        loadEmployees();
    }

    /** Fills tblEmployees using the search text (employee ID or name). */
    private void loadEmployees() {
        try {
            List<Employee> employees = employeeService.searchEmployees(view.txtSearchEmployee.getText());
            DefaultTableModel model = FormHelper.clearTable(view.tblEmployees);
            for (Employee e : employees) {
                model.addRow(new Object[]{
                    e.getEmployeeId(),
                    e.getFirstName(),
                    e.getLastName(),
                    e.getRole(),
                    e.getContactNo() == null ? "" : e.getContactNo(),
                    e.getEmail() == null ? "" : e.getEmail(),
                    e.getStatus()
                });
            }
        } catch (Exception ex) {
            FormHelper.showError(view, ex, "Employees");
        }
    }

    private void onAdd() {
        EmployeeFormDialog dialog = new EmployeeFormDialog(FormHelper.frameOf(view), true);
        EmployeeFormDialogService dialogService = new EmployeeFormDialogService(dialog);
        dialogService.init();
        dialog.setLocationRelativeTo(view);
        dialog.setVisible(true);
        refreshData();
        FormHelper.selectRowByKey(view.tblEmployees, dialogService.getSavedId());
    }

    private void onEdit() {
        if (view.tblEmployees.getSelectedRow() == -1) {
            JOptionPane.showMessageDialog(view, "Please select an employee to edit.");
            return;
        }
        EmployeeFormDialog dialog = new EmployeeFormDialog(FormHelper.frameOf(view), true);
        EmployeeFormDialogService dialogService = new EmployeeFormDialogService(dialog);
        dialogService.init();
        dialog.setLocationRelativeTo(view);
        String employeeId = FormHelper.selectedKey(view.tblEmployees);
        try {
            dialogService.loadEmployee(employeeService.getEmployee(employeeId));
        } catch (Exception ex) {
            FormHelper.showError(view, ex, "Cannot Edit Employee");
            dialog.dispose();
            refreshData();
            return;
        }
        dialog.setVisible(true);
        refreshData();
        FormHelper.selectRowByKey(view.tblEmployees, employeeId);
    }

    private void onDelete() {
        if (view.tblEmployees.getSelectedRow() == -1) {
            JOptionPane.showMessageDialog(view, "Please select an employee to delete.");
            return;
        }
        String employeeId = FormHelper.selectedKey(view.tblEmployees);
        String name = FormHelper.selectedValue(view.tblEmployees, 1) + " " + FormHelper.selectedValue(view.tblEmployees, 2);
        if (!FormHelper.confirm(view, "Delete employee " + employeeId + " (" + name + ")?")) {
            return;
        }
        try {
            employeeService.deleteEmployee(employeeId);
            loadEmployees();
            FormHelper.info(view, "Employee " + employeeId + " was deleted.");
        } catch (Exception ex) {
            FormHelper.showError(view, ex, "Cannot Delete Employee");
        }
    }
}
