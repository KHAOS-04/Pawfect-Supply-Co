package pawfectsupplyco.model;

/** One row of the employees table. */
public class Employee {

    private String employeeId;      // EMP-001
    private String firstName;
    private String lastName;
    private String role;            // Admin / Manager / Clerk / Stockroom Staff
    private String contactNo;       // optional
    private String email;           // optional, unique when given
    private String status;          // Active / Inactive

    /** "AJ Dionio" - used in combo boxes and reports. */
    public String getFullName() {
        return firstName + " " + lastName;
    }

    public String getEmployeeId() {
        return employeeId;
    }

    public void setEmployeeId(String employeeId) {
        this.employeeId = employeeId;
    }

    public String getFirstName() {
        return firstName;
    }

    public void setFirstName(String firstName) {
        this.firstName = firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public void setLastName(String lastName) {
        this.lastName = lastName;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }

    public String getContactNo() {
        return contactNo;
    }

    public void setContactNo(String contactNo) {
        this.contactNo = contactNo;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }
}
