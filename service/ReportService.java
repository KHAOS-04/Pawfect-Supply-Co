package pawfectsupplyco.service;

import java.time.LocalDate;
import java.util.List;
import pawfectsupplyco.dao.ReportDao;
import pawfectsupplyco.dao.impl.ReportDaoImpl;
import pawfectsupplyco.model.ReportFilter;
import pawfectsupplyco.model.ReportRow;
import pawfectsupplyco.util.BusinessRuleException;
import pawfectsupplyco.util.Fmt;

/**
 * One report per inventory sub-module:
 *   Receiving (Goods Receiving), Issuance (Stock-Out), Adjustment (Stock Adjustment).
 * Every filter is optional. PO number and supplier only apply to the Receiving report
 * and are ignored for the other two.
 */
public class ReportService {

    public static final String RECEIVING = "Receiving";
    public static final String ISSUANCE = "Issuance";
    public static final String ADJUSTMENT = "Adjustment";

    private final ReportDao reportDao = new ReportDaoImpl();

    /** The title used for printing, e.g. "Goods Receiving Report". */
    public String getTitle(String reportType) {
        if (ISSUANCE.equals(reportType)) {
            return "Stock Issuance Report";
        }
        if (ADJUSTMENT.equals(reportType)) {
            return "Stock Adjustment Report";
        }
        return "Goods Receiving Report";
    }

    /** True when the PO number and supplier filters apply to this report. */
    public boolean usesPurchaseFilters(String reportType) {
        return RECEIVING.equals(reportType);
    }

    public List<ReportRow> receivingReport(String startText, String endText, String poNumberText,
                                           String supplierId, String productId, String employeeId) {
        ReportFilter f = buildFilter(startText, endText, productId, employeeId);
        f.setPoNumber(Fmt.emptyToNull(poNumberText));
        f.setSupplierId(supplierId);
        return reportDao.receivingReport(f);
    }

    public List<ReportRow> issuanceReport(String startText, String endText, String productId, String employeeId) {
        return reportDao.issuanceReport(buildFilter(startText, endText, productId, employeeId));
    }

    public List<ReportRow> adjustmentReport(String startText, String endText, String productId, String employeeId) {
        return reportDao.adjustmentReport(buildFilter(startText, endText, productId, employeeId));
    }

    /** Runs the report of the given type (used by the Generate button). */
    public List<ReportRow> generate(String reportType, String startText, String endText, String poNumberText,
                                    String supplierId, String productId, String employeeId) {
        if (ISSUANCE.equals(reportType)) {
            return issuanceReport(startText, endText, productId, employeeId);
        }
        if (ADJUSTMENT.equals(reportType)) {
            return adjustmentReport(startText, endText, productId, employeeId);
        }
        return receivingReport(startText, endText, poNumberText, supplierId, productId, employeeId);
    }

    // Validates the shared filters: both dates optional, YYYY-MM-DD, and start not after end.
    private ReportFilter buildFilter(String startText, String endText, String productId, String employeeId) {
        LocalDate start = InputValidator.optionalDate(startText, "Start Date", "start");
        LocalDate end = InputValidator.optionalDate(endText, "End Date", "end");
        if (start != null && end != null && start.isAfter(end)) {
            throw new BusinessRuleException("Start Date cannot be after End Date.", "start");
        }
        ReportFilter f = new ReportFilter();
        f.setStartDate(start);
        f.setEndDate(end);
        f.setProductId(productId);
        f.setEmployeeId(employeeId);
        return f;
    }
}
