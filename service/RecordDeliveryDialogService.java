package pawfectsupplyco.service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.event.TableModelEvent;
import javax.swing.table.DefaultTableModel;
import pawfectsupplyco.FormHelper;
import pawfectsupplyco.RecordDeliveryDialog;
import pawfectsupplyco.model.GoodsReceiptItem;
import pawfectsupplyco.model.PurchaseOrder;
import pawfectsupplyco.model.PurchaseOrderItem;
import pawfectsupplyco.util.Fmt;

/** Screen service for RecordDeliveryDialog: enter "Receiving Now" per line and record the delivery. */
public class RecordDeliveryDialogService {

    // Column positions in tblDeliveryItems (fixed by the form).
    private static final int COL_RECEIVING_NOW = 3;
    private static final int COL_REMAINING = 4;
    private static final int COL_STATUS = 5;

    private final RecordDeliveryDialog view;
    private final ReceivingService receivingService = new ReceivingService();
    private final EmployeeService employeeService = new EmployeeService();
    private PurchaseOrder order;                                                    // the PO being received
    private List<PurchaseOrderItem> poLines = new ArrayList<PurchaseOrderItem>();   // one per table row
    private int[] receivingNow = new int[0];                                        // last valid value per row
    private boolean updatingTable = false;   // true while code writes cells
    private boolean confirming = false;      // true while Confirm finishes the cell being typed in
    private String rejectedMessage = null;   // set when that last typed value was refused
    private boolean saved = false;

    public RecordDeliveryDialogService(RecordDeliveryDialog view) {
        this.view = view;
    }

    public void init() {
        view.btnConfirmDelivery.addActionListener(e -> onConfirm());
        view.btnCancelDelivery.addActionListener(e -> view.dispose());
        // Only Active employees can receive goods.
        try {
            FormHelper.fillCombo(view.cmbDeliveryEmployee, employeeService.getActiveEmployeeLookup());
        } catch (Exception ex) {
            FormHelper.showError(view, ex, "Record Delivery");
        }
        view.txtDeliveryDate.setText(Fmt.date(LocalDate.now()));   // today by default

        // Live check: whenever "Receiving Now" is edited, validate it and recalculate "Remaining".
        view.tblDeliveryItems.getModel().addTableModelListener(e -> {
            if (updatingTable || e.getType() != TableModelEvent.UPDATE || e.getColumn() != COL_RECEIVING_NOW) {
                return;
            }
            for (int row = e.getFirstRow(); row <= e.getLastRow() && row < receivingNow.length; row++) {
                checkReceivingNow(row);
            }
        });
    }

    /** True only after the delivery was recorded. */
    public boolean isSaved() {
        return saved;
    }

    /**
     * Shows the PO and one row per line. "Receiving Now" starts at the remaining
     * quantity (a full delivery); lower it for a partial delivery.
     */
    public void loadOrder(PurchaseOrder po, List<PurchaseOrderItem> lines) {
        order = po;
        poLines = lines;
        receivingNow = new int[lines.size()];
        view.txtDeliveryPONumber.setText(po.getPoNumber());
        view.txtDeliverySupplier.setText(po.getSupplierName());

        updatingTable = true;
        try {
            DefaultTableModel model = FormHelper.clearTable(view.tblDeliveryItems);
            for (int i = 0; i < lines.size(); i++) {
                PurchaseOrderItem line = lines.get(i);
                receivingNow[i] = line.getRemaining();
                int remainingAfter = line.getRemaining() - receivingNow[i];   // 0 when the rest arrives now
                model.addRow(new Object[]{
                    line.getProductName(),
                    line.getQuantity(),           // Ordered
                    line.getQuantityReceived(),   // Previously Received
                    receivingNow[i],              // Receiving Now (editable)
                    remainingAfter,               // Remaining after this delivery
                    statusFor(remainingAfter)     // Status of this line after this delivery
                });
            }
        } finally {
            updatingTable = false;
        }
        showOrderStatus();
    }

    /**
     * The one place that turns a "Remaining" quantity into a status text.
     * Same rule the database update uses when the delivery is saved (updatePoStatusAfterReceiving):
     * nothing left = Received, anything left = Partially Received.
     */
    private String statusFor(int remaining) {
        return remaining == 0 ? PurchaseOrder.RECEIVED : PurchaseOrder.PARTIALLY_RECEIVED;
    }

    /**
     * Shows what Record Delivery will do to the whole PO: Received only when
     * every line has 0 remaining, so the total remaining is 0.
     */
    private void showOrderStatus() {
        int totalRemaining = 0;
        for (int i = 0; i < poLines.size(); i++) {
            totalRemaining += poLines.get(i).getRemaining() - receivingNow[i];
        }
        view.lblDeliveryOrderStatus.setText("Order status after this delivery: " + statusFor(totalRemaining));
    }

    /**
     * Validates the edited "Receiving Now" cell of one row: must be a whole number
     * from 0 to what is still outstanding. A bad value is put back to the last good one.
     */
    private void checkReceivingNow(int row) {
        DefaultTableModel model = (DefaultTableModel) view.tblDeliveryItems.getModel();
        PurchaseOrderItem line = poLines.get(row);
        int max = line.getRemaining();
        Object value = model.getValueAt(row, COL_RECEIVING_NOW);

        Integer typed;
        if (value == null || value.toString().trim().isEmpty()) {
            typed = 0;                                              // empty cell means nothing received
        } else if (value instanceof Number) {
            typed = ((Number) value).intValue();
        } else {
            typed = Fmt.parseWholeNumber(value.toString());
        }

        updatingTable = true;
        try {
            if (typed == null || typed < 0 || typed > max) {
                final String message = "Receiving Now for " + line.getProductName()
                        + " must be a whole number from 0 to " + max + ".";
                model.setValueAt(receivingNow[row], row, COL_RECEIVING_NOW);   // put the last good value back
                if (confirming) {
                    rejectedMessage = message;   // Confirm will show it and stop the save
                } else {
                    SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(view,
                            message, "Invalid Quantity", JOptionPane.WARNING_MESSAGE));
                }
            } else {
                receivingNow[row] = typed;
                model.setValueAt(typed, row, COL_RECEIVING_NOW);
            }
            // Remaining and Status always come from the last good value, so a refused value restores both.
            int remainingAfter = max - receivingNow[row];
            model.setValueAt(remainingAfter, row, COL_REMAINING);
            model.setValueAt(statusFor(remainingAfter), row, COL_STATUS);
        } finally {
            updatingTable = false;
        }
        showOrderStatus();
    }

    private void onConfirm() {
        if (order == null) {
            return;
        }
        // Finish any cell the user is still typing in, so its value is used.
        // If that value is refused, stop here: never save with numbers the user did not see.
        rejectedMessage = null;
        confirming = true;
        boolean finished;
        try {
            finished = !view.tblDeliveryItems.isEditing() || view.tblDeliveryItems.getCellEditor().stopCellEditing();
        } finally {
            confirming = false;
        }
        if (!finished || rejectedMessage != null) {
            JOptionPane.showMessageDialog(view,
                    rejectedMessage != null ? rejectedMessage : "Receiving Now must be a whole number.",
                    "Cannot Record Delivery", JOptionPane.WARNING_MESSAGE);
            view.tblDeliveryItems.requestFocusInWindow();
            return;
        }
        // One item per PO line with its "Receiving Now" quantity (0 lines are skipped by the service).
        List<GoodsReceiptItem> items = new ArrayList<GoodsReceiptItem>();
        int totalUnits = 0;
        for (int i = 0; i < poLines.size(); i++) {
            PurchaseOrderItem line = poLines.get(i);
            items.add(new GoodsReceiptItem(line.getPoItemId(), line.getProductId(), line.getProductName(), receivingNow[i]));
            totalUnits += receivingNow[i];
        }
        if (!FormHelper.confirm(view, "Record this delivery of " + totalUnits + " unit(s) for "
                + order.getPoNumber() + "? Stock will increase.")) {
            return;
        }
        try {
            String receiptId = receivingService.recordDelivery(
                    order,
                    view.txtDeliveryDate.getText(),
                    view.txtReceiptReference.getText(),
                    FormHelper.selectedId(view.cmbDeliveryEmployee),
                    items);
            saved = true;
            FormHelper.info(view, "Delivery " + receiptId + " was recorded. Stock has been updated.");
            view.dispose();
        } catch (Exception ex) {
            FormHelper.showError(view, ex, "Cannot Record Delivery");
            String field = FormHelper.fieldOf(ex);
            if ("date".equals(field)) {
                view.txtDeliveryDate.requestFocusInWindow();
            } else if ("reference".equals(field)) {
                view.txtReceiptReference.requestFocusInWindow();
            } else if ("employee".equals(field)) {
                view.cmbDeliveryEmployee.requestFocusInWindow();
            } else if ("lines".equals(field)) {
                view.tblDeliveryItems.requestFocusInWindow();
            }
        }
    }
}
