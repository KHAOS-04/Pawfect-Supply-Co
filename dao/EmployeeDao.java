package pawfectsupplyco.dao;

import java.util.List;
import pawfectsupplyco.model.Employee;
import pawfectsupplyco.model.LookupItem;

/** SQL operations for the employees table. */
public interface EmployeeDao {

    /** Inserts a new employee, assigns its ID (EMP-00x) and returns it. */
    String insert(Employee employee);

    void update(Employee employee);

    /** Throws RecordInUseException when the employee recorded any stock transaction. */
    void delete(String employeeId);

    /** Returns null when not found. */
    Employee findById(String employeeId);

    List<Employee> findAll();

    /** Matches the ID, first name, last name or full name. */
    List<Employee> search(String keyword);

    String peekNextId();

    /** ACTIVE employees only ("First Last"), for transaction combo boxes. */
    List<LookupItem> findLookup();

    /** ACTIVE Managers and Admins ("First Last"): the people who may approve, cancel or close a PO. */
    List<LookupItem> findApprovers();
}
