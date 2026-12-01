package pawfectsupplyco.dao;

import java.util.List;
import pawfectsupplyco.model.LookupItem;
import pawfectsupplyco.model.Supplier;

/** SQL operations for the suppliers table. */
public interface SupplierDao {

    /** Inserts a new supplier, assigns its ID (SUP-00x) and returns it. */
    String insert(Supplier supplier);

    void update(Supplier supplier);

    /** Throws RecordInUseException when purchase orders or products still use the supplier. */
    void delete(String supplierId);

    /** Returns null when not found. */
    Supplier findById(String supplierId);

    List<Supplier> findAll();

    /** Matches the ID, name or contact person. */
    List<Supplier> search(String keyword);

    String peekNextId();

    /** ALL suppliers, Active and Inactive, sorted by name (report filters). */
    List<LookupItem> findLookup();

    /** ACTIVE suppliers only (Create PO, Product form). */
    List<LookupItem> findActiveLookup();

}
