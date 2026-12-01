package pawfectsupplyco.service;

import java.util.List;
import pawfectsupplyco.dao.EmployeeDao;
import pawfectsupplyco.dao.impl.EmployeeDaoImpl;
import pawfectsupplyco.model.Employee;
import pawfectsupplyco.model.LookupItem;
import pawfectsupplyco.util.BusinessRuleException;

/** Validation and rules for employees. */
public class EmployeeService {

    public static final int NAME_MAX = 50;
    // The roles that may approve, cancel or close a purchase order.
    public static final String MANAGER = "Manager";
    public static final String ADMIN = "Admin";

    private final EmployeeDao employeeDao = new EmployeeDaoImpl();

    /** Search by employee ID or name. */
    public List<Employee> searchEmployees(String keyword) {
        return employeeDao.search(keyword);
    }

    public Employee getEmployee(String employeeId) {
        Employee e = employeeDao.findById(employeeId);
        if (e == null) {
            throw new BusinessRuleException("This employee no longer exists. The list will be refreshed.");
        }
        return e;
    }

    public String peekNextEmployeeId() {
        return employeeDao.peekNextId();
    }

    /** Active employees only, for receiving, stock-out, adjustment and report combo boxes. */
    public List<LookupItem> getActiveEmployeeLookup() {
        return employeeDao.findLookup();
    }

    /** Active Managers and Admins, for the "Approved by" / "Authorized by" combo boxes. */
    public List<LookupItem> getApproverLookup() {
        return employeeDao.findApprovers();
    }

    /** True when the employee is Active and a Manager or Admin (may approve, cancel or close a PO). */
    public boolean isApprover(String employeeId) {
        if (employeeId == null) {
            return false;
        }
        Employee e = employeeDao.findById(employeeId);
        return e != null && "Active".equals(e.getStatus())
                && (MANAGER.equals(e.getRole()) || ADMIN.equals(e.getRole()));
    }

    /** employeeId = null means a NEW employee. Returns the employee ID. */
    public String saveEmployee(String employeeId, String firstNameText, String lastNameText, String roleText,
                               String contactText, String emailText, String statusText) {
        Employee e = new Employee();
        e.setEmployeeId(employeeId);
        e.setFirstName(InputValidator.required(firstNameText, "First Name", NAME_MAX, "firstName"));
        e.setLastName(InputValidator.required(lastNameText, "Last Name", NAME_MAX, "lastName"));
        // Contact number and email are required so every employee can be reached;
        // the email must also be unique (checked by the database).
        e.setContactNo(InputValidator.requiredPhone(contactText, "Contact Number", "contact"));
        e.setEmail(InputValidator.requiredEmail(emailText, "Email", "email"));
        e.setRole(InputValidator.oneOf(roleText, "role", "role", "Admin", "Manager", "Clerk", "Stockroom Staff"));
        e.setStatus(InputValidator.oneOf(statusText, "status", "status", "Active", "Inactive"));

        if (employeeId == null) {
            return employeeDao.insert(e);
        }
        employeeDao.update(e);
        return employeeId;
    }

    /** Fails with RecordInUseException when the employee recorded any stock transaction. */
    public void deleteEmployee(String employeeId) {
        if (employeeId == null) {
            throw new BusinessRuleException("Please select an employee to delete.");
        }
        employeeDao.delete(employeeId);
    }
}
