package pawfectsupplyco.dao.impl;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import pawfectsupplyco.dao.BaseDao;
import pawfectsupplyco.dao.ProductDao;
import pawfectsupplyco.model.LookupItem;
import pawfectsupplyco.model.Product;
import pawfectsupplyco.util.BusinessRuleException;
import pawfectsupplyco.util.DaoException;
import pawfectsupplyco.util.RecordInUseException;

public class ProductDaoImpl extends BaseDao implements ProductDao {

    private static final String ID_PREFIX = "PRD";
    private static final int ID_DIGITS = 3;

    // Shared SELECT: product columns plus the category name and the supplier's details.
    private static final String SELECT_PRODUCT =
            "SELECT p.product_id, p.product_name, p.category_id, c.category_name, p.description, "
            + "p.base_price, p.selling_price, p.current_stock, p.reorder_level, p.expiry_date, p.status, "
            + "p.supplier_id, s.supplier_name, s.contact_person, s.contact_number, s.status AS supplier_status "
            + "FROM products p "
            + "JOIN categories c ON c.category_id = p.category_id "
            + "JOIN suppliers s ON s.supplier_id = p.supplier_id ";

    @Override
    public String insert(Product product) {
        Connection conn = null;
        try {
            conn = getConnection();
            beginTransaction(conn);

            String id = generateId(conn, ID_PREFIX, ID_DIGITS);
            // current_stock is NOT in the list: a new product always starts at 0 (column default).
            String sql = "INSERT INTO products (product_id, product_name, category_id, supplier_id, description, "
                    + "base_price, selling_price, reorder_level, expiry_date, status) "
                    + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, id);
                ps.setString(2, product.getProductName());
                ps.setString(3, product.getCategoryId());
                ps.setString(4, product.getSupplierId());
                ps.setString(5, product.getDescription());
                ps.setBigDecimal(6, product.getBasePrice());
                ps.setBigDecimal(7, product.getSellingPrice());
                ps.setInt(8, product.getReorderLevel());
                ps.setDate(9, toSqlDate(product.getExpiryDate()));
                ps.setString(10, product.getStatus());
                ps.executeUpdate();
            }

            commit(conn);
            product.setProductId(id);
            return id;
        } catch (SQLException e) {
            rollbackQuietly(conn);
            throw translate(e, product.getProductName(), "save");
        } finally {
            restoreAutoCommit(conn);
            closeQuietly(conn);
        }
    }

    @Override
    public void update(Product product) {
        // current_stock is deliberately left out: only receiving, issuance and adjustment change stock.
        String sql = "UPDATE products SET product_name = ?, category_id = ?, supplier_id = ?, description = ?, "
                + "base_price = ?, selling_price = ?, reorder_level = ?, expiry_date = ?, status = ? "
                + "WHERE product_id = ?";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, product.getProductName());
            ps.setString(2, product.getCategoryId());
            ps.setString(3, product.getSupplierId());
            ps.setString(4, product.getDescription());
            ps.setBigDecimal(5, product.getBasePrice());
            ps.setBigDecimal(6, product.getSellingPrice());
            ps.setInt(7, product.getReorderLevel());
            ps.setDate(8, toSqlDate(product.getExpiryDate()));
            ps.setString(9, product.getStatus());
            ps.setString(10, product.getProductId());
            if (ps.executeUpdate() == 0) {
                throw new BusinessRuleException("This product no longer exists.");
            }
        } catch (SQLException e) {
            throw translate(e, product.getProductName(), "update");
        }
    }

    @Override
    public void delete(String productId) {
        String sql = "DELETE FROM products WHERE product_id = ?";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, productId);
            if (ps.executeUpdate() == 0) {
                throw new BusinessRuleException("This product no longer exists.");
            }
        } catch (SQLException e) {
            if (isRowReferenced(e)) {
                // Purchase order lines or stock movements point to this product.
                throw new RecordInUseException("This product has purchase or stock history and cannot be deleted. "
                        + "Set it to Inactive instead.");
            }
            throw new DaoException("Could not delete the product.", e);
        }
    }

    @Override
    public Product findById(String productId) {
        String sql = SELECT_PRODUCT + "WHERE p.product_id = ?";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, productId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapRow(rs) : null;
            }
        } catch (SQLException e) {
            throw new DaoException("Could not load the product.", e);
        }
    }

    @Override
    public List<Product> findAll() {
        return search("", null);
    }

    @Override
    public List<Product> search(String keyword, String categoryIdOrNull) {
        // "? IS NULL OR ..." lets one fixed SQL handle both "all categories" and one category.
        String sql = SELECT_PRODUCT
                + "WHERE (? IS NULL OR p.category_id = ?) "
                + "AND (p.product_id LIKE ? OR p.product_name LIKE ?) "
                + "ORDER BY p.product_id";
        List<Product> list = new ArrayList<Product>();
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            String pattern = likePattern(keyword);
            ps.setString(1, categoryIdOrNull);
            ps.setString(2, categoryIdOrNull);
            ps.setString(3, pattern);
            ps.setString(4, pattern);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
            }
        } catch (SQLException e) {
            throw new DaoException("Could not load the products.", e);
        }
        return list;
    }

    @Override
    public String peekNextId() {
        return peekId(ID_PREFIX, ID_DIGITS);
    }

    @Override
    public List<LookupItem> findLookup() {
        // Only Active products may be ordered, issued or adjusted.
        String sql = "SELECT product_id, product_name FROM products WHERE status = 'Active' ORDER BY product_name";
        List<LookupItem> list = new ArrayList<LookupItem>();
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(new LookupItem(rs.getString("product_id"), rs.getString("product_name")));
            }
        } catch (SQLException e) {
            throw new DaoException("Could not load the product list.", e);
        }
        return list;
    }

    private Product mapRow(ResultSet rs) throws SQLException {
        Product p = new Product();
        p.setProductId(rs.getString("product_id"));
        p.setProductName(rs.getString("product_name"));
        p.setCategoryId(rs.getString("category_id"));
        p.setCategoryName(rs.getString("category_name"));
        p.setDescription(rs.getString("description"));
        p.setBasePrice(rs.getBigDecimal("base_price"));
        p.setSellingPrice(rs.getBigDecimal("selling_price"));
        java.sql.Date expiry = rs.getDate("expiry_date");
        p.setExpiryDate(expiry == null ? null : expiry.toLocalDate());
        p.setSupplierId(rs.getString("supplier_id"));
        p.setSupplierName(rs.getString("supplier_name"));
        p.setSupplierContactPerson(rs.getString("contact_person"));
        p.setSupplierContactNumber(rs.getString("contact_number"));
        p.setSupplierStatus(rs.getString("supplier_status"));
        p.setCurrentStock(rs.getInt("current_stock"));
        p.setReorderLevel(rs.getInt("reorder_level"));
        p.setStatus(rs.getString("status"));
        return p;
    }

    private static java.sql.Date toSqlDate(java.time.LocalDate date) {
        return date == null ? null : java.sql.Date.valueOf(date);
    }

    private RuntimeException translate(SQLException e, String name, String action) {
        if (isDuplicateKey(e, "uq_product_name")) {
            return new BusinessRuleException("A product named \"" + name + "\" already exists.", "name");
        }
        if (isMissingParent(e)) {
            return new BusinessRuleException("The selected category or supplier no longer exists. Please choose another.");
        }
        if (isCheckViolation(e)) {
            // Safety net for chk_products_margin / price checks (the service checks first).
            return new BusinessRuleException("Selling Price cannot be lower than the Base Price.", "price");
        }
        return new DaoException("Could not " + action + " the product.", e);
    }
}
