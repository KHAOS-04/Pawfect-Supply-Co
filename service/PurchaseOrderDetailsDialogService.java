package pawfectsupplyco.service;

import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import java.time.LocalDate;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JTable;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import pawfectsupplyco.FormHelper;
import pawfectsupplyco.PurchaseOrderDetailsDialog;
import pawfectsupplyco.model.PurchaseOrder;
import pawfectsupplyco.model.PurchaseOrderItem;
import pawfectsupplyco.model.StatusChange;
import pawfectsupplyco.util.Fmt;

/** Screen service for PurchaseOrderDetailsDialog: shows one PO, read-only. */
public class PurchaseOrderDetailsDialogService {

    private static final int COL_REMAINING = 3;   // Product, Ordered, Received, Remaining, Unit Cost, Subtotal
    private static final Color MISSING_COLOR = new Color(232, 131, 42);   // the app's orange

    private final PurchaseOrderDetailsDialog view;
    private boolean highlightMissing = false;   // true only for a Partially Received order

    public PurchaseOrderDetailsDialogService(PurchaseOrderDetailsDialog view) {
        this.view = view;
    }

    public void init() {
        view.btnCloseDetails.addActionListener(e -> view.dispose());
        // In a Partially Received order, quantities still missing are shown in bold orange.
        view.tblDetailLines.getColumnModel().getColumn(COL_REMAINING).setCellRenderer(new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
                                                           boolean hasFocus, int row, int column) {
                super.getTableCellRendererComponent(table, value, isSelected, false, row, column);
                setBorder(BorderFactory.createEmptyBorder(0, 10, 0, 10));   // same padding as the other cells
                boolean missing = highlightMissing && value instanceof Integer && (Integer) value > 0;
                setFont(table.getFont().deriveFont(missing ? Font.BOLD : Font.PLAIN));
                setForeground(missing ? MISSING_COLOR : table.getForeground());
                return this;
            }
        });
    }

    /** Shows one purchase order: header labels, its lines and, if partly delivered, what is still missing. */
    public void loadOrder(PurchaseOrder po, List<PurchaseOrderItem> lines) {
        view.lblDetailPONumber.setText(po.getPoNumber());
        view.lblDetailSupplier.setText(po.getSupplierName());
        view.lblDetailOrderDate.setText(Fmt.date(po.getOrderDate()));
        view.lblDetailStatus.setText(po.getStatus());
        view.lblDetailTotal.setText("PHP " + Fmt.money(po.getTotalAmount()));
        showStatusDetails(po);

        boolean partial = po.isPartiallyReceived();
        highlightMissing = partial;
        int unitsMissing = 0;
        int productsMissing = 0;

        // Every order shows the same 6 columns, so the table never changes shape.
        DefaultTableModel model = FormHelper.clearTable(view.tblDetailLines);
        for (PurchaseOrderItem line : lines) {
            model.addRow(new Object[]{
                line.getProductName(),
                line.getQuantity(),           // Ordered
                line.getQuantityReceived(),   // Received so far
                line.getRemaining(),          // Remaining = Ordered - Received
                Fmt.money(line.getUnitCost()),
                Fmt.money(line.getSubtotal())
            });
            if (line.getRemaining() > 0) {
                unitsMissing += line.getRemaining();
                productsMissing++;
            }
        }

        // The summary only makes sense while a delivery is incomplete.
        view.lblDetailRemainingSummary.setText("Still to receive: " + unitsMissing + " unit" + (unitsMissing == 1 ? "" : "s")
                + " across " + productsMissing + " product" + (productsMissing == 1 ? "" : "s"));
        view.lblDetailRemainingSummary.setVisible(partial);
    }

    /**
     * The lines under the header: expected date, who approved it, an Overdue warning
     * (only for a sent order whose date has passed) and the last status change.
     * A hidden label takes no space, so nothing jumps around.
     */
    private void showStatusDetails(PurchaseOrder po) {
        LocalDate today = LocalDate.now();
        view.lblDetailExpected.setText("Expected: "
                + (po.getExpectedDelivery() == null ? "not set" : Fmt.date(po.getExpectedDelivery())));
        view.lblDetailApprovedBy.setText(po.getApprovedByName() == null
                ? "Not yet approved"
                : "Approved by " + po.getApprovedByName() + " on " + Fmt.date(po.getApprovedAt().toLocalDate()));

        // Overdue is a warning worked out from the dates, never a stored status.
        long daysLate = po.daysOverdue(today);
        view.lblDetailOverdue.setText("Overdue by " + daysLate + (daysLate == 1 ? " day" : " days"));
        view.lblDetailOverdue.setVisible(po.isOverdue(today));

        // e.g. "Closed on 2026-11-28 by Kaye Emperado: Supplier cannot deliver the balance"
        StatusChange last = po.getLastChange();
        if (last == null) {
            view.lblDetailLastChange.setVisible(false);
        } else {
            String text = last.getToStatus() + " on " + Fmt.date(last.getChangedAt().toLocalDate())
                    + (last.getChangedByName() == null ? "" : " by " + last.getChangedByName())
                    + (last.getReason() == null ? "" : ": " + last.getReason());
            view.lblDetailLastChange.setText(text);
            view.lblDetailLastChange.setToolTipText(text);   // a long reason is cut with "..." in the label
            view.lblDetailLastChange.setVisible(true);
        }
    }
}
