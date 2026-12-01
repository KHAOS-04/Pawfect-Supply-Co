package pawfectsupplyco.service;

import java.awt.print.PrinterException;
import java.text.MessageFormat;
import java.util.List;
import javax.swing.JOptionPane;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;
import pawfectsupplyco.FormHelper;
import pawfectsupplyco.Refreshable;
import pawfectsupplyco.ReportsPanel;
import pawfectsupplyco.model.ReportRow;
import pawfectsupplyco.util.BusinessRuleException;
import pawfectsupplyco.util.Fmt;

/** Screen service for ReportsPanel: switch report, apply the filters, generate and print. */
public class ReportsPanelService implements Refreshable {

    private final ReportsPanel view;
    private final ReportService reportService = new ReportService();
    private final SupplierService supplierService = new SupplierService();
    private final ProductService productService = new ProductService();
    private final EmployeeService employeeService = new EmployeeService();

    // Which report the Generate and Print buttons work on: Receiving, Issuance or Adjustment.
    private String currentReport = ReportService.RECEIVING;

    public ReportsPanelService(ReportsPanel view) {
        this.view = view;
    }

    public void init() {
        view.btnViewReceivingReport.addActionListener(e -> switchReport(ReportService.RECEIVING));
        view.btnViewIssuanceReport.addActionListener(e -> switchReport(ReportService.ISSUANCE));
        view.btnViewAdjustmentReport.addActionListener(e -> switchReport(ReportService.ADJUSTMENT));
        view.btnGenerateReport.addActionListener(e -> onGenerate());
        view.btnPrintReport.addActionListener(e -> onPrint());
        // Enter in the PO number box generates the report.
        view.txtReportPONumber.addActionListener(e -> view.btnGenerateReport.doClick());
        switchReport(ReportService.RECEIVING);
        refreshData();
    }

    /** Called every time the screen opens: reload the filter lists, then rebuild the current report. */
    @Override
    public void refreshData() {
        try {
            FormHelper.fillCombo(view.cmbReportSupplier, supplierService.getSupplierLookup());   // all suppliers
            FormHelper.fillCombo(view.cmbReportProduct, productService.getActiveProductLookup());
            FormHelper.fillCombo(view.cmbReportEmployee, employeeService.getActiveEmployeeLookup());
        } catch (Exception ex) {
            FormHelper.showError(view, ex, "Reports");
            return;
        }
        try {
            showRows(runCurrentReport());
        } catch (BusinessRuleException ex) {
            // A half-typed filter (e.g. a wrong date) should not pop up a warning just for opening
            // the screen. The table is cleared; Generate shows the message.
            FormHelper.clearTable(view.tblReportResults);
        } catch (Exception ex) {
            FormHelper.showError(view, ex, "Reports");
        }
    }

    /** Remembers the chosen report, enables only the filters it uses and clears the old results. */
    private void switchReport(String reportType) {
        currentReport = reportType;
        // PO number and supplier only exist for receiving; they are ignored for the other two reports.
        boolean purchaseFilters = reportService.usesPurchaseFilters(reportType);
        view.txtReportPONumber.setEnabled(purchaseFilters);
        view.cmbReportSupplier.setEnabled(purchaseFilters);
        view.tblReportResults.setToolTipText(reportService.getTitle(reportType));
        FormHelper.clearTable(view.tblReportResults);
    }

    private List<ReportRow> runCurrentReport() {
        return reportService.generate(
                currentReport,
                view.txtReportStartDate.getText(),
                view.txtReportEndDate.getText(),
                view.txtReportPONumber.getText(),
                FormHelper.selectedId(view.cmbReportSupplier),
                FormHelper.selectedId(view.cmbReportProduct),
                FormHelper.selectedId(view.cmbReportEmployee));
    }

    /** Fills tblReportResults with the six report columns. */
    private void showRows(List<ReportRow> rows) {
        boolean signed = ReportService.ADJUSTMENT.equals(currentReport);
        DefaultTableModel model = FormHelper.clearTable(view.tblReportResults);
        for (ReportRow r : rows) {
            model.addRow(new Object[]{
                Fmt.date(r.getDate()),
                r.getReference(),
                r.getProductName(),
                signed ? Fmt.signed(r.getQuantity()) : String.valueOf(r.getQuantity()),
                r.getEmployeeName(),
                r.getDetails()
            });
        }
    }

    private void onGenerate() {
        try {
            List<ReportRow> rows = runCurrentReport();
            showRows(rows);
            if (rows.isEmpty()) {
                JOptionPane.showMessageDialog(view,
                        "The " + reportService.getTitle(currentReport) + " has no records for these filters.",
                        reportService.getTitle(currentReport), JOptionPane.INFORMATION_MESSAGE);
            }
        } catch (Exception ex) {
            FormHelper.showError(view, ex, "Cannot Generate Report");
            String field = FormHelper.fieldOf(ex);
            if ("start".equals(field)) {
                view.txtReportStartDate.requestFocusInWindow();
            } else if ("end".equals(field)) {
                view.txtReportEndDate.requestFocusInWindow();
            }
        }
    }

    private void onPrint() {
        if (view.tblReportResults.getRowCount() == 0) {
            JOptionPane.showMessageDialog(view, "Please generate a report with at least one row first.");
            return;
        }
        try {
            // Prints exactly what is on screen, scaled to the page width, with the report title on top.
            String title = reportService.getTitle(currentReport);
            view.tblReportResults.print(JTable.PrintMode.FIT_WIDTH,
                    new MessageFormat(title),
                    new MessageFormat("Pawfect Supply Co. - Page {0}"));
        } catch (PrinterException ex) {
            ex.printStackTrace();
            JOptionPane.showMessageDialog(view, "The report could not be printed: " + ex.getMessage(),
                    "Print Error", JOptionPane.ERROR_MESSAGE);
        }
    }
}
