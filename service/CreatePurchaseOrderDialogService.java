package pawfectsupplyco.service;

import java.awt.Font;
import java.awt.GridLayout;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.table.DefaultTableModel;
import pawfectsupplyco.CreatePurchaseOrderDialog;
import pawfectsupplyco.FormHelper;
import pawfectsupplyco.model.PurchaseOrderItem;
import pawfectsupplyco.util.Fmt;

/** Screen service for CreatePurchaseOrderDialog: build the lines, then save as Draft or Ordered. */
public class CreatePurchaseOrderDialogService {

    private final CreatePurchaseOrderDialog view;
    private final PurchaseOrderService purchaseOrderService = new PurchaseOrderService();
    private final EmployeeService employeeService = new EmployeeService();   // approvers (Managers / Admins)
    private final SupplierService supplierService = new SupplierService();
    private final ProductService productService = new ProductService();

    // The order lines being built. The table is redrawn from this list, so they always match.
    private final List<PurchaseOrderItem> lines = new ArrayList<PurchaseOrderItem>();
    private boolean saved = false;
    private String savedPoNumber = null;

    public CreatePurchaseOrderDialogService(CreatePurchaseOrderDialog view) {
        this.view = view;
    }

    /** Fills the combos from the registries and shows the next PO number. */
    public void init() {
        view.btnAddProduct.addActionListener(e -> onAddLine());
        view.btnRemovePOItem.addActionListener(e -> onRemoveLine());
        view.btnSaveDraft.addActionListener(e -> saveOrder(null));    // Draft: not approved yet, can be placed or discarded
        view.btnPlaceOrder.addActionListener(e -> onPlaceOrder());
        view.btnCancelPOForm.addActionListener(e -> view.dispose());
        // Enter in the unit cost field adds the line.
        view.txtPurchaseUnitCost.addActionListener(e -> view.btnAddProduct.doClick());
        try {
            // New orders only go to Active suppliers (Inactive ones are kept for history).
            FormHelper.fillCombo(view.cmbSupplier, supplierService.getActiveSupplierLookup());
            FormHelper.fillCombo(view.cmbProduct, productService.getActiveProductLookup());   // Active products only
            view.txtPONumber.setText(purchaseOrderService.peekNextPoNumber());
        } catch (Exception ex) {
            FormHelper.showError(view, ex, "Create Purchase Order");
        }
        showLines();
    }

    /** True only after the order was saved. */
    public boolean isSaved() {
        return saved;
    }

    /** The new PO number (null if not saved). */
    public String getSavedPoNumber() {
        return savedPoNumber;
    }

    /** Redraws tblPOItems from the list and updates the total label. */
    private void showLines() {
        DefaultTableModel model = FormHelper.clearTable(view.tblPOItems);
        for (PurchaseOrderItem line : lines) {
            model.addRow(new Object[]{
                line.getProductName(),
                line.getQuantity(),
                Fmt.money(line.getUnitCost()),
                Fmt.money(line.getSubtotal())
            });
        }
        // The total always equals the sum of the line subtotals.
        view.lblPOTotalValue.setText("PHP " + Fmt.money(purchaseOrderService.computeTotal(lines)));
    }

    private void onAddLine() {
        // No database call here: the line is only kept in the list until the order is saved.
        try {
            view.spnOrderQuantity.commitEdit();   // accept a number typed into the spinner
        } catch (java.text.ParseException ex) {
            JOptionPane.showMessageDialog(view, "Quantity must be a whole number greater than 0.",
                    "Cannot Add Line", JOptionPane.WARNING_MESSAGE);
            view.spnOrderQuantity.requestFocusInWindow();
            return;
        }
        try {
            Object selected = view.cmbProduct.getSelectedItem();
            purchaseOrderService.addLine(
                    lines,
                    FormHelper.selectedId(view.cmbProduct),
                    String.valueOf(selected),
                    ((Number) view.spnOrderQuantity.getValue()).intValue(),
                    view.txtPurchaseUnitCost.getText());
            showLines();
            // Ready for the next line.
            view.cmbProduct.setSelectedIndex(0);
            view.spnOrderQuantity.setValue(1);
            view.txtPurchaseUnitCost.setText("");
            view.cmbProduct.requestFocusInWindow();
        } catch (Exception ex) {
            FormHelper.showError(view, ex, "Cannot Add Line");
            focusField(FormHelper.fieldOf(ex));
        }
    }

    private void onRemoveLine() {
        if (view.tblPOItems.getSelectedRow() == -1) {
            JOptionPane.showMessageDialog(view, "Please select an order line to remove.");
            return;
        }
        // No database call: remove from the list, then redraw the table and total.
        int index = view.tblPOItems.convertRowIndexToModel(view.tblPOItems.getSelectedRow());
        lines.remove(index);
        showLines();
    }

    /**
     * Place Order straight from this form: like placing a Draft, it must be approved
     * by a Manager or Admin, so the same "Approved by" question is asked first.
     */
    private void onPlaceOrder() {
        JComboBox<Object> approvedBy = new JComboBox<Object>(new Object[]{"Select a Manager or Admin"});   // placeholder
        approvedBy.setFont(new Font("Dialog", Font.PLAIN, 18));
        try {
            FormHelper.fillCombo(approvedBy, employeeService.getApproverLookup());
        } catch (Exception ex) {
            FormHelper.showError(view, ex, "Cannot Place Order");
            return;
        }
        JLabel note = new JLabel("The order will be approved and sent to the supplier (status Ordered).");
        JLabel caption = new JLabel("Approved by (Manager or Admin)");
        note.setFont(new Font("Dialog", Font.PLAIN, 18));
        caption.setFont(new Font("Dialog", Font.BOLD, 18));
        JPanel panel = new JPanel(new GridLayout(0, 1, 0, 6));
        panel.add(note);
        panel.add(caption);
        panel.add(approvedBy);
        if (JOptionPane.showConfirmDialog(view, panel, "Place Order", JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) {
            return;
        }
        String approver = FormHelper.selectedId(approvedBy);
        if (approver == null) {
            JOptionPane.showMessageDialog(view, "Choose the Manager or Admin who approves this order.",
                    "Cannot Place Order", JOptionPane.WARNING_MESSAGE);
            return;
        }
        saveOrder(approver);
    }

    /** Saves the order: approverOrNull = null saves a Draft, otherwise it is approved and saved as Ordered. */
    private void saveOrder(String approverOrNull) {
        try {
            String poNumber = purchaseOrderService.createOrder(
                    FormHelper.selectedId(view.cmbSupplier),
                    view.txtExpectedDelivery.getText(),
                    lines,
                    approverOrNull);
            saved = true;
            savedPoNumber = poNumber;
            FormHelper.info(view, "Purchase order " + poNumber + " was saved as "
                    + (approverOrNull == null ? "Draft." : "Ordered (approved and sent to the supplier)."));
            view.dispose();
        } catch (Exception ex) {
            FormHelper.showError(view, ex, "Cannot Save Order");
            focusField(FormHelper.fieldOf(ex));
        }
    }

    // Puts the cursor in the field named by a validation error.
    private void focusField(String field) {
        if (field == null) {
            return;
        }
        switch (field) {
            case "supplier":         view.cmbSupplier.requestFocusInWindow(); break;
            case "expectedDelivery": view.txtExpectedDelivery.requestFocusInWindow(); break;
            case "product":          view.cmbProduct.requestFocusInWindow(); break;
            case "quantity":         view.spnOrderQuantity.requestFocusInWindow(); break;
            case "unitCost":         view.txtPurchaseUnitCost.requestFocusInWindow(); break;
            default:                 break;
        }
    }
}
