package pawfectsupplyco.service;

import java.awt.Font;
import java.awt.GridLayout;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.table.DefaultTableModel;
import pawfectsupplyco.CreatePurchaseOrderDialog;
import pawfectsupplyco.FormHelper;
import pawfectsupplyco.PurchaseManagementPanel;
import pawfectsupplyco.PurchaseOrderDetailsDialog;
import pawfectsupplyco.RecordDeliveryDialog;
import pawfectsupplyco.Refreshable;
import pawfectsupplyco.UiStyle;
import pawfectsupplyco.model.PurchaseOrder;
import pawfectsupplyco.util.Fmt;

/** Screen service for PurchaseManagementPanel: KPI cards, PO list, filters and every PO action. */
public class PurchaseManagementPanelService implements Refreshable {

    private final PurchaseManagementPanel view;
    private final PurchaseOrderService purchaseOrderService = new PurchaseOrderService();
    private final EmployeeService employeeService = new EmployeeService();   // approvers (Managers / Admins)
    private final ReceivingService receivingService = new ReceivingService();
    // The orders shown in the table, by PO number, so the buttons can ask each one what it allows.
    private final Map<String, PurchaseOrder> shownOrders = new HashMap<String, PurchaseOrder>();

    // Common reasons the user can pick (or overwrite) when stopping an order.
    private static final String[] CANCEL_REASONS = {
        "Ordered by mistake", "Supplier cannot supply", "Price changed", "No longer needed"};
    private static final String[] CLOSE_REASONS = {
        "Supplier cannot deliver the balance", "Balance no longer needed", "Item discontinued"};
    private static final Font PANEL_FONT = new Font("Dialog", Font.PLAIN, 18);
    private static final Font PANEL_BOLD = new Font("Dialog", Font.BOLD, 18);

    public PurchaseManagementPanelService(PurchaseManagementPanel view) {
        this.view = view;
    }

    public void init() {
        view.btnCreatePO.addActionListener(e -> onCreatePO());
        view.btnPlaceSelectedOrder.addActionListener(e -> onPlaceOrder());
        view.btnViewDetails.addActionListener(e -> onViewDetails());
        view.btnRecordDelivery.addActionListener(e -> onRecordDelivery());
        view.btnCancelOrder.addActionListener(e -> onCancelOrClose());   // Discard Draft / Cancel Order / Close Order
        // The buttons follow the status of the selected row.
        view.tblPurchaseOrders.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                updateButtons();
            }
        });
        view.cmbFilterPOStatus.addActionListener(e -> loadOrders());     // the status filter applies right away
        view.btnSearchPO.addActionListener(e -> loadOrders());           // PO number or supplier + status filter
        view.txtSearchPO.addActionListener(e -> view.btnSearchPO.doClick());   // Enter searches
        refreshData();
    }

    /** Called every time the screen opens: KPI cards and the order list. */
    @Override
    public void refreshData() {
        loadKpis();
        loadOrders();
    }

    /** The four KPI cards: total orders and the count per status. */
    private void loadKpis() {
        try {
            Map<String, Integer> counts = purchaseOrderService.getStatusCounts();
            int total = 0;
            for (Integer n : counts.values()) {
                total += n;
            }
            view.lblTotalOrdersValue.setText(String.valueOf(total));
            view.lblOrderedValue.setText(String.valueOf(counts.get(PurchaseOrder.ORDERED)));
            view.lblPartialValue.setText(String.valueOf(counts.get(PurchaseOrder.PARTIALLY_RECEIVED)));
            view.lblReceivedValue.setText(String.valueOf(counts.get(PurchaseOrder.RECEIVED)));
        } catch (Exception ex) {
            FormHelper.showError(view, ex, "Purchase Orders");
        }
    }

    /** Fills tblPurchaseOrders using the status filter and the search text. */
    private void loadOrders() {
        try {
            // The first item ("All Statuses") means no filter; "Overdue" is worked out by the service.
            String filter = view.cmbFilterPOStatus.getSelectedIndex() <= 0
                    ? null : String.valueOf(view.cmbFilterPOStatus.getSelectedItem());
            List<PurchaseOrder> orders = purchaseOrderService.searchOrders(filter, view.txtSearchPO.getText());
            DefaultTableModel model = FormHelper.clearTable(view.tblPurchaseOrders);
            shownOrders.clear();
            for (PurchaseOrder po : orders) {
                shownOrders.put(po.getPoNumber(), po);
                model.addRow(new Object[]{
                    po.getPoNumber(),
                    po.getSupplierName(),
                    Fmt.date(po.getOrderDate()),
                    Fmt.money(po.getTotalAmount()),
                    po.getStatus()
                });
            }
        } catch (Exception ex) {
            FormHelper.showError(view, ex, "Purchase Orders");
        }
        updateButtons();   // nothing is selected after a reload
    }

    /** The order on the selected row, or null when no row is selected. */
    private PurchaseOrder selectedOrder() {
        if (view.tblPurchaseOrders.getSelectedRow() == -1) {
            return null;
        }
        return shownOrders.get(FormHelper.selectedKey(view.tblPurchaseOrders));
    }

    /**
     * Enables only the actions the selected order allows (the rules live in PurchaseOrder.canX()).
     * The red button changes its job: Discard Draft, Cancel Order (nothing received yet) or
     * Close Order (partly received). The services check every rule again, so this is only a guide.
     */
    private void updateButtons() {
        PurchaseOrder po = selectedOrder();
        boolean selected = po != null;
        UiStyle.setActionEnabled(view.btnPlaceSelectedOrder, selected && po.canPlace());
        UiStyle.setActionEnabled(view.btnViewDetails, selected);
        UiStyle.setActionEnabled(view.btnRecordDelivery, selected && po.canReceive());
        UiStyle.setActionEnabled(view.btnCancelOrder, selected && (po.canCancel() || po.canClose()));
        if (selected && po.isDraft()) {
            view.btnCancelOrder.setText("Discard Draft");
        } else if (selected && po.canClose()) {
            view.btnCancelOrder.setText("Close Order");
        } else {
            view.btnCancelOrder.setText("Cancel Order");
        }
    }

    private void onCreatePO() {
        CreatePurchaseOrderDialog dialog = new CreatePurchaseOrderDialog(FormHelper.frameOf(view), true);
        CreatePurchaseOrderDialogService dialogService = new CreatePurchaseOrderDialogService(dialog);
        dialogService.init();
        dialog.setLocationRelativeTo(view);
        dialog.setVisible(true);
        refreshData();
        FormHelper.selectRowByKey(view.tblPurchaseOrders, dialogService.getSavedPoNumber());
    }

    /**
     * Place Order = a Manager/Admin approves the Draft and it is sent to the supplier.
     * The panel asks who approves and the delivery date promised to the supplier.
     */
    private void onPlaceOrder() {
        PurchaseOrder po = selectedOrder();
        if (po == null) {
            JOptionPane.showMessageDialog(view, "Please select an order to place.");
            return;
        }
        JComboBox<Object> approvedBy = approverCombo();
        JTextField expected = new JTextField(po.getExpectedDelivery() == null ? "" : Fmt.date(po.getExpectedDelivery()));
        expected.setFont(PANEL_FONT);
        UiStyle.padField(expected);
        JPanel panel = form(summaryOf(po),
                "Approved by (Manager or Admin)", approvedBy,
                "Expected delivery (yyyy-MM-dd)", expected);
        // The panel stays open until the order is placed or the user cancels; a refused try can be corrected.
        while (JOptionPane.showConfirmDialog(view, panel, "Place Order " + po.getPoNumber(),
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) == JOptionPane.OK_OPTION) {
            try {
                purchaseOrderService.placeOrder(po.getPoNumber(), FormHelper.selectedId(approvedBy), expected.getText());
                refreshData();
                FormHelper.selectRowByKey(view.tblPurchaseOrders, po.getPoNumber());
                FormHelper.info(view, "Order " + po.getPoNumber() + " was approved by " + approvedBy.getSelectedItem()
                        + " and is now Ordered.");
                return;
            } catch (Exception ex) {
                FormHelper.showError(view, ex, "Cannot Place Order");
            }
        }
    }

    private void onViewDetails() {
        if (view.tblPurchaseOrders.getSelectedRow() == -1) {
            JOptionPane.showMessageDialog(view, "Please select an order to view.");
            return;
        }
        PurchaseOrderDetailsDialog dialog = new PurchaseOrderDetailsDialog(FormHelper.frameOf(view), true);
        PurchaseOrderDetailsDialogService dialogService = new PurchaseOrderDetailsDialogService(dialog);
        dialogService.init();
        dialog.setLocationRelativeTo(view);
        String poNumber = FormHelper.selectedKey(view.tblPurchaseOrders);
        try {
            dialogService.loadOrder(purchaseOrderService.getOrder(poNumber), purchaseOrderService.getOrderLines(poNumber));
        } catch (Exception ex) {
            FormHelper.showError(view, ex, "Order Details");
            dialog.dispose();
            refreshData();
            return;
        }
        dialog.setVisible(true);
    }

    private void onRecordDelivery() {
        if (view.tblPurchaseOrders.getSelectedRow() == -1) {
            JOptionPane.showMessageDialog(view, "Please select an order to record a delivery for.");
            return;
        }
        RecordDeliveryDialog dialog = new RecordDeliveryDialog(FormHelper.frameOf(view), true);
        RecordDeliveryDialogService dialogService = new RecordDeliveryDialogService(dialog);
        dialogService.init();
        dialog.setLocationRelativeTo(view);
        String poNumber = FormHelper.selectedKey(view.tblPurchaseOrders);
        try {
            // Refuses Draft, Received and Cancelled orders with a clear message.
            PurchaseOrder po = receivingService.getReceivableOrder(poNumber);
            dialogService.loadOrder(po, purchaseOrderService.getOrderLines(poNumber));
        } catch (Exception ex) {
            FormHelper.showError(view, ex, "Cannot Record Delivery");
            dialog.dispose();
            refreshData();
            return;
        }
        dialog.setVisible(true);
        refreshData();   // status, KPI cards
        FormHelper.selectRowByKey(view.tblPurchaseOrders, poNumber);
    }

    /** The red button: Discard Draft, Cancel Order or Close Order, depending on the selected order. */
    private void onCancelOrClose() {
        PurchaseOrder po = selectedOrder();
        if (po == null) {
            JOptionPane.showMessageDialog(view, "Please select an order first.");
            return;
        }
        if (po.isDraft()) {
            discardDraft(po);
        } else if (po.canClose()) {
            stopOrder(po, true);
        } else {
            stopOrder(po, false);   // the service refuses if this order cannot be cancelled
        }
    }

    // A Draft was never sent to the supplier, so a confirmation is enough.
    private void discardDraft(PurchaseOrder po) {
        if (!FormHelper.confirm(view, "Discard draft " + po.getPoNumber() + "? It was never sent to the supplier.")) {
            return;
        }
        try {
            purchaseOrderService.cancelOrder(po.getPoNumber(), null, null);
            refreshData();
            FormHelper.selectRowByKey(view.tblPurchaseOrders, po.getPoNumber());
            FormHelper.info(view, "Draft " + po.getPoNumber() + " was discarded.");
        } catch (Exception ex) {
            FormHelper.showError(view, ex, "Cannot Discard Draft");
        }
    }

    /**
     * Cancel an Ordered order, or Close a Partially Received one. Both need a Manager/Admin
     * and a reason (pick a common one or type your own).
     */
    private void stopOrder(PurchaseOrder po, boolean close) {
        String action = close ? "Close Order" : "Cancel Order";
        JComboBox<Object> authorizedBy = approverCombo();
        JComboBox<String> reason = new JComboBox<String>(close ? CLOSE_REASONS : CANCEL_REASONS);
        reason.setEditable(true);
        reason.setSelectedItem("");
        reason.setFont(PANEL_FONT);
        String note = close
                ? "Stock already received stays. The rest of the order is no longer expected."
                : "Nothing was received yet. The order will be stopped.";
        JPanel panel = form(summaryOf(po) + "  -  " + note,
                "Authorized by (Manager or Admin)", authorizedBy,
                "Reason", reason);
        while (JOptionPane.showConfirmDialog(view, panel, action + " " + po.getPoNumber(),
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) == JOptionPane.OK_OPTION) {
            try {
                String reasonText = reason.getEditor().getItem() == null ? "" : reason.getEditor().getItem().toString();
                if (close) {
                    purchaseOrderService.closeOrder(po.getPoNumber(), FormHelper.selectedId(authorizedBy), reasonText);
                } else {
                    purchaseOrderService.cancelOrder(po.getPoNumber(), FormHelper.selectedId(authorizedBy), reasonText);
                }
                refreshData();
                FormHelper.selectRowByKey(view.tblPurchaseOrders, po.getPoNumber());
                FormHelper.info(view, "Order " + po.getPoNumber() + (close ? " was closed." : " was cancelled."));
                return;
            } catch (Exception ex) {
                FormHelper.showError(view, ex, "Cannot " + action);
            }
        }
    }

    // ------------------------------------------------------------------
    // Small input panels shown inside a JOptionPane
    // ------------------------------------------------------------------

    /** "PO-2026-0005 · PetLine Distributors Inc. · PHP 8,264.00" */
    private static String summaryOf(PurchaseOrder po) {
        return po.getPoNumber() + " \u00b7 " + po.getSupplierName() + " \u00b7 PHP " + Fmt.money(po.getTotalAmount());
    }

    /** Active Managers and Admins only: the people who may approve, cancel or close. */
    private JComboBox<Object> approverCombo() {
        JComboBox<Object> combo = new JComboBox<Object>(new Object[]{"Select a Manager or Admin"});   // placeholder
        combo.setFont(PANEL_FONT);
        try {
            FormHelper.fillCombo(combo, employeeService.getApproverLookup());
        } catch (Exception ex) {
            FormHelper.showError(view, ex, "Purchase Orders");
        }
        return combo;
    }

    /** A read-only summary line, then caption / input pairs, one under the other (fonts 18). */
    private static JPanel form(String summary, Object... captionAndInput) {
        JPanel panel = new JPanel(new GridLayout(0, 1, 0, 6));
        JLabel top = new JLabel(summary);
        top.setFont(PANEL_BOLD);
        panel.add(top);
        for (int i = 0; i < captionAndInput.length; i += 2) {
            JLabel caption = new JLabel((String) captionAndInput[i]);
            caption.setFont(PANEL_BOLD);
            panel.add(caption);
            panel.add((java.awt.Component) captionAndInput[i + 1]);
        }
        return panel;
    }
}
