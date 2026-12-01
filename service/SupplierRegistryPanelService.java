package pawfectsupplyco.service;

import java.awt.Component;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JOptionPane;
import javax.swing.JTable;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableCellRenderer;
import javax.swing.table.TableColumn;
import pawfectsupplyco.FormHelper;
import pawfectsupplyco.Refreshable;
import pawfectsupplyco.SupplierFormDialog;
import pawfectsupplyco.SupplierRegistryPanel;
import pawfectsupplyco.model.Supplier;

/** Screen service for SupplierRegistryPanel: supplier list, search, add, edit, delete. */
public class SupplierRegistryPanelService implements Refreshable {

    private final SupplierRegistryPanel view;
    private final SupplierService supplierService = new SupplierService();

    public SupplierRegistryPanelService(SupplierRegistryPanel view) {
        this.view = view;
    }

    public void init() {
        fitColumns();
        view.btnAddSupplier.addActionListener(e -> onAdd());
        view.btnEditSupplier.addActionListener(e -> onEdit());
        view.btnDeleteSupplier.addActionListener(e -> onDelete());
        view.btnSearchSupplier.addActionListener(e -> loadSuppliers());   // ID, name or contact person
        view.txtSupplierSearch.addActionListener(e -> view.btnSearchSupplier.doClick());   // Enter searches
        refreshData();
    }

    /** Called when the screen opens: reload the list (keeps the current search text). */
    @Override
    public void refreshData() {
        loadSuppliers();
    }

    /** Fills tblSuppliers using the search text (ID, name or contact person). */
    private void loadSuppliers() {
        try {
            List<Supplier> suppliers = supplierService.searchSuppliers(view.txtSupplierSearch.getText());
            DefaultTableModel model = FormHelper.clearTable(view.tblSuppliers);
            for (Supplier s : suppliers) {
                model.addRow(new Object[]{
                    s.getSupplierId(),
                    s.getSupplierName(),
                    blankIfNull(s.getContactPerson()),
                    blankIfNull(s.getContactNumber()),
                    blankIfNull(s.getEmail()),
                    blankIfNull(s.getAddress()),
                    s.getStatus()                     // drawn as a status pill
                });
            }
        } catch (Exception ex) {
            FormHelper.showError(view, ex, "Suppliers");
        }
    }

    /**
     * The 7 columns always fit the visible width, so there is never a horizontal scroll bar.
     * Each column gets a share by importance (Name and Address the most). The key columns (ID, Name,
     * Email, Status) never get narrower than their header; Contact Person, Contact Number and
     * Address may shrink. Long cell text ends with "..." and shows in full as a tooltip
     * (and in the Supplier form).
     */
    private void fitColumns() {
        JTable table = view.tblSuppliers;
        table.setAutoResizeMode(JTable.AUTO_RESIZE_ALL_COLUMNS);
        int[] widths = {120, 260, 130, 130, 160, 270, 100};   // ID, Name, Person, Number, Email, Address, Status
        boolean[] keepHeader = {true, true, false, false, true, false, true};
        TableCellRenderer headerRenderer = table.getTableHeader().getDefaultRenderer();
        for (int i = 0; i < widths.length; i++) {
            TableColumn column = table.getColumnModel().getColumn(i);
            int headerWidth = headerRenderer.getTableCellRendererComponent(
                    table, column.getHeaderValue(), false, false, -1, i).getPreferredSize().width;
            column.setMinWidth(keepHeader[i] ? headerWidth : 60);
            column.setPreferredWidth(Math.max(widths[i], column.getMinWidth()));
        }
        // Same 10 px cell padding as the other tables, plus the full text as a tooltip.
        table.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable t, Object value, boolean isSelected,
                                                           boolean hasFocus, int row, int col) {
                super.getTableCellRendererComponent(t, value, isSelected, false, row, col);
                setBorder(BorderFactory.createEmptyBorder(0, 10, 0, 10));
                setToolTipText(value == null || value.toString().isEmpty() ? null : value.toString());
                return this;
            }
        });
    }

    private static String blankIfNull(String text) {
        return text == null ? "" : text;
    }

    private void onAdd() {
        SupplierFormDialog dialog = new SupplierFormDialog(FormHelper.frameOf(view), true);
        SupplierFormDialogService dialogService = new SupplierFormDialogService(dialog);
        dialogService.init();
        dialog.setLocationRelativeTo(view);
        dialog.setVisible(true);
        refreshData();
        FormHelper.selectRowByKey(view.tblSuppliers, dialogService.getSavedId());
    }

    private void onEdit() {
        if (view.tblSuppliers.getSelectedRow() == -1) {
            JOptionPane.showMessageDialog(view, "Please select a supplier to edit.");
            return;
        }
        SupplierFormDialog dialog = new SupplierFormDialog(FormHelper.frameOf(view), true);
        SupplierFormDialogService dialogService = new SupplierFormDialogService(dialog);
        dialogService.init();
        dialog.setLocationRelativeTo(view);
        String supplierId = FormHelper.selectedKey(view.tblSuppliers);
        try {
            dialogService.loadSupplier(supplierService.getSupplier(supplierId));
        } catch (Exception ex) {
            FormHelper.showError(view, ex, "Cannot Edit Supplier");
            dialog.dispose();
            refreshData();
            return;
        }
        dialog.setVisible(true);
        refreshData();
        FormHelper.selectRowByKey(view.tblSuppliers, supplierId);
    }

    private void onDelete() {
        if (view.tblSuppliers.getSelectedRow() == -1) {
            JOptionPane.showMessageDialog(view, "Please select a supplier to delete.");
            return;
        }
        String supplierId = FormHelper.selectedKey(view.tblSuppliers);
        String name = FormHelper.selectedValue(view.tblSuppliers, 1);
        if (!FormHelper.confirm(view, "Delete supplier " + supplierId + " (" + name + ")?")) {
            return;
        }
        try {
            supplierService.deleteSupplier(supplierId);
            loadSuppliers();
            FormHelper.info(view, "Supplier " + supplierId + " was deleted.");
        } catch (Exception ex) {
            FormHelper.showError(view, ex, "Cannot Delete Supplier");
        }
    }
}
