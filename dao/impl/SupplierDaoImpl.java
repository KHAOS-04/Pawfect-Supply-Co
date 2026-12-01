package pawfectsupplyco.dao.impl;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import pawfectsupplyco.dao.BaseDao;
import pawfectsupplyco.dao.SupplierDao;
import pawfectsupplyco.model.LookupItem;
import pawfectsupplyco.model.Supplier;
import pawfectsupplyco.util.BusinessRuleException;
import pawfectsupplyco.util.DaoException;
import pawfectsupplyco.util.RecordInUseException;

public class SupplierDaoImpl extends BaseDao implements SupplierDao {

    private static final String ID_PREFIX = "SUP";
    private static final int ID_DIGITS = 3;

    private static final String SELECT_SUPPLIER =
            "SELECT s.supplier_id, s.supplier_name, s.contact_person, s.contact_number, s.email, s.address, s.status "
            + "FROM suppliers s ";

    @Override
    public String insert(Supplier supplier) {
        Connection conn = null;
        try {
            conn = getConnection();
            beginTransaction(conn);

            String id = generateId(conn, ID_PREFIX, ID_DIGITS);
            String sql = "INSERT INTO suppliers (supplier_id, supplier_name, contact_person, contact_number, "
                    + "email, address, status) VALUES (?, ?, ?, ?, ?, ?, ?)";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, id);
                ps.setString(2, supplier.getSupplierName());
                ps.setString(3, supplier.getContactPerson());
                ps.setString(4, supplier.getContactNumber());
                ps.setString(5, supplier.getEmail());
                ps.setString(6, supplier.getAddress());
                ps.setString(7, supplier.getStatus());
                ps.executeUpdate();
            }

            commit(conn);
            supplier.setSupplierId(id);
            return id;
        } catch (SQLException e) {
            rollbackQuietly(conn);
            throw translate(e, supplier.getSupplierName(), "save");
        } finally {
            restoreAutoCommit(conn);
            closeQuietly(conn);
        }
    }

    @Override
    public void update(Supplier supplier) {
        String sql = "UPDATE suppliers SET supplier_name = ?, contact_person = ?, contact_number = ?, "
                + "email = ?, address = ?, status = ? WHERE supplier_id = ?";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, supplier.getSupplierName());
            ps.setString(2, supplier.getContactPerson());
            ps.setString(3, supplier.getContactNumber());
            ps.setString(4, supplier.getEmail());
            ps.setString(5, supplier.getAddress());
            ps.setString(6, supplier.getStatus());
            ps.setString(7, supplier.getSupplierId());
            if (ps.executeUpdate() == 0) {
                throw new BusinessRuleException("This supplier no longer exists.");
            }
        } catch (SQLException e) {
            throw translate(e, supplier.getSupplierName(), "update");
        }
    }

    @Override
    public void delete(String supplierId) {
        String sql = "DELETE FROM suppliers WHERE supplier_id = ?";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, supplierId);
            if (ps.executeUpdate() == 0) {
                throw new BusinessRuleException("This supplier no longer exists.");
            }
        } catch (SQLException e) {
            if (isRowReferenced(e)) {
                // Purchase orders or products still point to this supplier.
                throw new RecordInUseException("This supplier has purchase orders or products and cannot be deleted. "
                        + "Set it to Inactive instead.");
            }
            throw new DaoException("Could not delete the supplier.", e);
        }
    }

    @Override
    public Supplier findById(String supplierId) {
        String sql = SELECT_SUPPLIER + "WHERE s.supplier_id = ?";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, supplierId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapRow(rs) : null;
            }
        } catch (SQLException e) {
            throw new DaoException("Could not load the supplier.", e);
        }
    }

    @Override
    public List<Supplier> findAll() {
        return search("");
    }

    @Override
    public List<Supplier> search(String keyword) {
        String sql = SELECT_SUPPLIER
                + "WHERE s.supplier_id LIKE ? OR s.supplier_name LIKE ? OR s.contact_person LIKE ? "
                + "ORDER BY s.supplier_id";
        List<Supplier> list = new ArrayList<Supplier>();
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            String pattern = likePattern(keyword);
            ps.setString(1, pattern);
            ps.setString(2, pattern);
            ps.setString(3, pattern);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
            }
        } catch (SQLException e) {
            throw new DaoException("Could not load the suppliers.", e);
        }
        return list;
    }

    @Override
    public String peekNextId() {
        return peekId(ID_PREFIX, ID_DIGITS);
    }

    @Override
    public List<LookupItem> findLookup() {
        return lookup("SELECT supplier_id, supplier_name FROM suppliers ORDER BY supplier_name");
    }

    @Override
    public List<LookupItem> findActiveLookup() {
        // Inactive suppliers stay in the registry but are not offered for new orders or products.
        return lookup("SELECT supplier_id, supplier_name FROM suppliers WHERE status = 'Active' ORDER BY supplier_name");
    }


    private List<LookupItem> lookup(String sql) {
        List<LookupItem> list = new ArrayList<LookupItem>();
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(new LookupItem(rs.getString("supplier_id"), rs.getString("supplier_name")));
            }
        } catch (SQLException e) {
            throw new DaoException("Could not load the supplier list.", e);
        }
        return list;
    }

    private Supplier mapRow(ResultSet rs) throws SQLException {
        Supplier s = new Supplier();
        s.setSupplierId(rs.getString("supplier_id"));
        s.setSupplierName(rs.getString("supplier_name"));
        s.setContactPerson(rs.getString("contact_person"));
        s.setContactNumber(rs.getString("contact_number"));
        s.setEmail(rs.getString("email"));
        s.setAddress(rs.getString("address"));
        s.setStatus(rs.getString("status"));
        return s;
    }


    private RuntimeException translate(SQLException e, String name, String action) {
        if (isDuplicateKey(e, "uq_supplier_name")) {
            return new BusinessRuleException("A supplier named \"" + name + "\" already exists.", "name");
        }
        return new DaoException("Could not " + action + " the supplier.", e);
    }
}
