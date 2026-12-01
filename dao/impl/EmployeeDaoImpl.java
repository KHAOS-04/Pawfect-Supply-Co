package pawfectsupplyco.dao.impl;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import pawfectsupplyco.dao.BaseDao;
import pawfectsupplyco.dao.EmployeeDao;
import pawfectsupplyco.model.Employee;
import pawfectsupplyco.model.LookupItem;
import pawfectsupplyco.util.BusinessRuleException;
import pawfectsupplyco.util.DaoException;
import pawfectsupplyco.util.RecordInUseException;

public class EmployeeDaoImpl extends BaseDao implements EmployeeDao {

    private static final String ID_PREFIX = "EMP";
    private static final int ID_DIGITS = 3;

    private static final String SELECT_EMPLOYEE =
            "SELECT employee_id, first_name, last_name, role, contact_no, email, status FROM employees ";

    @Override
    public String insert(Employee employee) {
        Connection conn = null;
        try {
            conn = getConnection();
            beginTransaction(conn);

            String id = generateId(conn, ID_PREFIX, ID_DIGITS);
            String sql = "INSERT INTO employees (employee_id, first_name, last_name, role, contact_no, email, status) "
                    + "VALUES (?, ?, ?, ?, ?, ?, ?)";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, id);
                ps.setString(2, employee.getFirstName());
                ps.setString(3, employee.getLastName());
                ps.setString(4, employee.getRole());
                ps.setString(5, employee.getContactNo());
                ps.setString(6, employee.getEmail());
                ps.setString(7, employee.getStatus());
                ps.executeUpdate();
            }

            commit(conn);
            employee.setEmployeeId(id);
            return id;
        } catch (SQLException e) {
            rollbackQuietly(conn);
            throw translate(e, employee.getEmail(), "save");
        } finally {
            restoreAutoCommit(conn);
            closeQuietly(conn);
        }
    }

    @Override
    public void update(Employee employee) {
        String sql = "UPDATE employees SET first_name = ?, last_name = ?, role = ?, contact_no = ?, "
                + "email = ?, status = ? WHERE employee_id = ?";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, employee.getFirstName());
            ps.setString(2, employee.getLastName());
            ps.setString(3, employee.getRole());
            ps.setString(4, employee.getContactNo());
            ps.setString(5, employee.getEmail());
            ps.setString(6, employee.getStatus());
            ps.setString(7, employee.getEmployeeId());
            if (ps.executeUpdate() == 0) {
                throw new BusinessRuleException("This employee no longer exists.");
            }
        } catch (SQLException e) {
            throw translate(e, employee.getEmail(), "update");
        }
    }

    @Override
    public void delete(String employeeId) {
        String sql = "DELETE FROM employees WHERE employee_id = ?";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, employeeId);
            if (ps.executeUpdate() == 0) {
                throw new BusinessRuleException("This employee no longer exists.");
            }
        } catch (SQLException e) {
            if (isRowReferenced(e)) {
                // Receipts, issuances, adjustments or movements name this employee (audit trail).
                throw new RecordInUseException("This employee has recorded stock transactions and cannot be deleted. "
                        + "Set the employee to Inactive instead.");
            }
            throw new DaoException("Could not delete the employee.", e);
        }
    }

    @Override
    public Employee findById(String employeeId) {
        String sql = SELECT_EMPLOYEE + "WHERE employee_id = ?";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, employeeId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapRow(rs) : null;
            }
        } catch (SQLException e) {
            throw new DaoException("Could not load the employee.", e);
        }
    }

    @Override
    public List<Employee> findAll() {
        return search("");
    }

    @Override
    public List<Employee> search(String keyword) {
        String sql = SELECT_EMPLOYEE
                + "WHERE employee_id LIKE ? OR first_name LIKE ? OR last_name LIKE ? "
                + "OR CONCAT(first_name, ' ', last_name) LIKE ? "
                + "ORDER BY employee_id";
        List<Employee> list = new ArrayList<Employee>();
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            String pattern = likePattern(keyword);
            for (int i = 1; i <= 4; i++) {
                ps.setString(i, pattern);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
            }
        } catch (SQLException e) {
            throw new DaoException("Could not load the employees.", e);
        }
        return list;
    }

    @Override
    public String peekNextId() {
        return peekId(ID_PREFIX, ID_DIGITS);
    }

    @Override
    public List<LookupItem> findLookup() {
        // Only Active employees may record transactions.
        return lookup("SELECT employee_id, first_name, last_name FROM employees "
                + "WHERE status = 'Active' ORDER BY first_name, last_name");
    }

    @Override
    public List<LookupItem> findApprovers() {
        // Purchase orders are approved, cancelled and closed by an Active Manager or Admin only.
        return lookup("SELECT employee_id, first_name, last_name FROM employees "
                + "WHERE status = 'Active' AND role IN ('Manager', 'Admin') ORDER BY first_name, last_name");
    }

    private List<LookupItem> lookup(String sql) {
        List<LookupItem> list = new ArrayList<LookupItem>();
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(new LookupItem(rs.getString("employee_id"),
                        rs.getString("first_name") + " " + rs.getString("last_name")));
            }
        } catch (SQLException e) {
            throw new DaoException("Could not load the employee list.", e);
        }
        return list;
    }

    private Employee mapRow(ResultSet rs) throws SQLException {
        Employee e = new Employee();
        e.setEmployeeId(rs.getString("employee_id"));
        e.setFirstName(rs.getString("first_name"));
        e.setLastName(rs.getString("last_name"));
        e.setRole(rs.getString("role"));
        e.setContactNo(rs.getString("contact_no"));
        e.setEmail(rs.getString("email"));
        e.setStatus(rs.getString("status"));
        return e;
    }

    private RuntimeException translate(SQLException e, String email, String action) {
        if (isDuplicateKey(e, "uq_employee_email")) {
            return new BusinessRuleException("Another employee already uses the email \"" + email + "\".", "email");
        }
        return new DaoException("Could not " + action + " the employee.", e);
    }
}
