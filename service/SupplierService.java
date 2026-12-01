package pawfectsupplyco.service;

import java.util.List;
import pawfectsupplyco.dao.SupplierDao;
import pawfectsupplyco.dao.impl.SupplierDaoImpl;
import pawfectsupplyco.model.LookupItem;
import pawfectsupplyco.model.Supplier;
import pawfectsupplyco.util.BusinessRuleException;

/**
 * Validation and rules for suppliers.
 *  - Name, contact person, contact number, email and address are all required.
 *  - Status: Active suppliers can get new orders; Inactive ones are kept for history only.
 */
public class SupplierService {

    public static final int NAME_MAX = 100;
    public static final int CONTACT_PERSON_MAX = 100;
    public static final int ADDRESS_MAX = 255;

    public static final String ACTIVE = "Active";
    public static final String INACTIVE = "Inactive";


    private final SupplierDao supplierDao = new SupplierDaoImpl();

    /** Search by supplier ID, name or contact person. */
    public List<Supplier> searchSuppliers(String keyword) {
        return supplierDao.search(keyword);
    }

    public Supplier getSupplier(String supplierId) {
        Supplier s = supplierDao.findById(supplierId);
        if (s == null) {
            throw new BusinessRuleException("This supplier no longer exists. The list will be refreshed.");
        }
        return s;
    }

    public String peekNextSupplierId() {
        return supplierDao.peekNextId();
    }

    /** All suppliers, Active and Inactive (report filters: old orders can be from Inactive suppliers). */
    public List<LookupItem> getSupplierLookup() {
        return supplierDao.findLookup();
    }

    /** Active suppliers only (Create PO and the Product form). */
    public List<LookupItem> getActiveSupplierLookup() {
        return supplierDao.findActiveLookup();
    }

    /** True when the supplier exists and is Active. */
    public boolean isActive(String supplierId) {
        Supplier s = supplierDao.findById(supplierId);
        return s != null && ACTIVE.equals(s.getStatus());
    }

    // ------------------------------------------------------------------
    // Saving
    // ------------------------------------------------------------------

    /** supplierId = null means a NEW supplier. Returns the supplier ID. */
    public String saveSupplier(String supplierId, String nameText, String contactPersonText,
                               String contactNumberText, String emailText, String addressText,
                               String statusText) {
        Supplier s = new Supplier();
        s.setSupplierId(supplierId);
        // All five fields are required so a supplier can always be contacted about an order.
        s.setSupplierName(InputValidator.required(nameText, "Supplier Name", NAME_MAX, "name"));
        s.setContactPerson(InputValidator.required(contactPersonText, "Contact Person", CONTACT_PERSON_MAX, "contactPerson"));
        s.setContactNumber(InputValidator.requiredPhone(contactNumberText, "Contact Number", "contactNumber"));
        s.setEmail(InputValidator.requiredEmail(emailText, "Supplier Email", "email"));
        s.setAddress(InputValidator.required(addressText, "Supplier Address", ADDRESS_MAX, "address"));
        s.setStatus(InputValidator.oneOf(statusText, "status", "status", ACTIVE, INACTIVE));

        if (supplierId == null) {
            return supplierDao.insert(s);
        }
        supplierDao.update(s);
        return supplierId;
    }

    /** Fails with RecordInUseException when purchase orders or products still use the supplier. */
    public void deleteSupplier(String supplierId) {
        if (supplierId == null) {
            throw new BusinessRuleException("Please select a supplier to delete.");
        }
        supplierDao.delete(supplierId);
    }
}
