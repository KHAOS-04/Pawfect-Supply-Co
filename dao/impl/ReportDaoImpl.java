package pawfectsupplyco.dao.impl;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import pawfectsupplyco.dao.BaseDao;
import pawfectsupplyco.dao.ReportDao;
import pawfectsupplyco.model.ReportFilter;
import pawfectsupplyco.model.ReportRow;
import pawfectsupplyco.util.DaoException;

/**
 * The three report views share the same column names, so one query shape
 * serves all three reports; only the view name changes.
 */
public class ReportDaoImpl extends BaseDao implements ReportDao {

    @Override
    public List<ReportRow> receivingReport(ReportFilter filter) {
        return runReport("v_receiving_report", filter);
    }

    @Override
    public List<ReportRow> issuanceReport(ReportFilter filter) {
        return runReport("v_issuance_report", filter);
    }

    @Override
    public List<ReportRow> adjustmentReport(ReportFilter filter) {
        return runReport("v_adjustment_report", filter);
    }

    /**
     * viewName is one of the three fixed names above (never user text), so adding it
     * to the SQL is safe. Every user value goes through a ? placeholder.
     * Each filter uses "? IS NULL OR ...": a null filter matches every row.
     */
    private List<ReportRow> runReport(String viewName, ReportFilter f) {
        String sql = "SELECT report_date, reference, product_name, quantity, employee_name, details "
                + "FROM " + viewName + " "
                + "WHERE (? IS NULL OR report_date >= ?) "
                + "AND (? IS NULL OR report_date <= ?) "
                + "AND (? IS NULL OR po_number LIKE ?) "
                + "AND (? IS NULL OR supplier_id = ?) "
                + "AND (? IS NULL OR product_id = ?) "
                + "AND (? IS NULL OR employee_id = ?) "
                + "ORDER BY sort_time DESC, reference, product_name";
        List<ReportRow> rows = new ArrayList<ReportRow>();
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            setDatePair(ps, 1, f.getStartDate() == null ? null : Date.valueOf(f.getStartDate()));
            setDatePair(ps, 3, f.getEndDate() == null ? null : Date.valueOf(f.getEndDate()));
            ps.setString(5, f.getPoNumber());
            ps.setString(6, f.getPoNumber() == null ? null : likePattern(f.getPoNumber()));
            ps.setString(7, f.getSupplierId());
            ps.setString(8, f.getSupplierId());
            ps.setString(9, f.getProductId());
            ps.setString(10, f.getProductId());
            ps.setString(11, f.getEmployeeId());
            ps.setString(12, f.getEmployeeId());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    ReportRow row = new ReportRow();
                    row.setDate(rs.getDate("report_date").toLocalDate());
                    row.setReference(rs.getString("reference"));
                    row.setProductName(rs.getString("product_name"));
                    row.setQuantity(rs.getInt("quantity"));
                    row.setEmployeeName(rs.getString("employee_name"));
                    row.setDetails(rs.getString("details"));
                    rows.add(row);
                }
            }
        } catch (SQLException e) {
            throw new DaoException("Could not build the report.", e);
        }
        return rows;
    }

    // The same date goes into two placeholders: "? IS NULL" and the comparison.
    private static void setDatePair(PreparedStatement ps, int index, Date date) throws SQLException {
        if (date == null) {
            ps.setNull(index, Types.DATE);
            ps.setNull(index + 1, Types.DATE);
        } else {
            ps.setDate(index, date);
            ps.setDate(index + 1, date);
        }
    }
}
