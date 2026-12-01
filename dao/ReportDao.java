package pawfectsupplyco.dao;

import java.util.List;
import pawfectsupplyco.model.ReportFilter;
import pawfectsupplyco.model.ReportRow;

/** The three sub-module reports. Each reads one report view; all filters are optional. */
public interface ReportDao {

    /** Sub-module 1 report: one row per received product line (v_receiving_report). */
    List<ReportRow> receivingReport(ReportFilter filter);

    /** Sub-module 2 report: one row per stock-out (v_issuance_report). */
    List<ReportRow> issuanceReport(ReportFilter filter);

    /** Sub-module 3 report: one row per adjustment, quantity = signed difference (v_adjustment_report). */
    List<ReportRow> adjustmentReport(ReportFilter filter);
}
