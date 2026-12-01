package pawfectsupplyco.dao.impl;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import pawfectsupplyco.dao.BaseDao;
import pawfectsupplyco.dao.CategoryDao;
import pawfectsupplyco.model.Category;
import pawfectsupplyco.model.LookupItem;
import pawfectsupplyco.util.BusinessRuleException;
import pawfectsupplyco.util.DaoException;
import pawfectsupplyco.util.RecordInUseException;

public class CategoryDaoImpl extends BaseDao implements CategoryDao {

    private static final String ID_PREFIX = "CAT";
    private static final int ID_DIGITS = 3;

    @Override
    public String insert(Category category) {
        Connection conn = null;
        try {
            conn = getConnection();
            beginTransaction(conn);   // ID reservation + insert succeed or fail together

            String id = generateId(conn, ID_PREFIX, ID_DIGITS);
            String sql = "INSERT INTO categories (category_id, category_name) VALUES (?, ?)";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, id);
                ps.setString(2, category.getCategoryName());
                ps.executeUpdate();
            }

            commit(conn);
            category.setCategoryId(id);
            return id;
        } catch (SQLException e) {
            rollbackQuietly(conn);
            throw translate(e, category.getCategoryName(), "save");
        } finally {
            restoreAutoCommit(conn);
            closeQuietly(conn);
        }
    }

    @Override
    public void update(Category category) {
        String sql = "UPDATE categories SET category_name = ? WHERE category_id = ?";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, category.getCategoryName());
            ps.setString(2, category.getCategoryId());
            if (ps.executeUpdate() == 0) {
                throw new BusinessRuleException("This category no longer exists.");
            }
        } catch (SQLException e) {
            throw translate(e, category.getCategoryName(), "update");
        }
    }

    @Override
    public void delete(String categoryId) {
        String sql = "DELETE FROM categories WHERE category_id = ?";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, categoryId);
            if (ps.executeUpdate() == 0) {
                throw new BusinessRuleException("This category no longer exists.");
            }
        } catch (SQLException e) {
            if (isRowReferenced(e)) {
                // ON DELETE RESTRICT: products still point to this category.
                throw new RecordInUseException("This category still has products and cannot be deleted. "
                        + "Move those products to another category first.");
            }
            throw new DaoException("Could not delete the category.", e);
        }
    }

    @Override
    public Category findById(String categoryId) {
        String sql = "SELECT category_id, category_name FROM categories WHERE category_id = ?";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, categoryId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapRow(rs) : null;
            }
        } catch (SQLException e) {
            throw new DaoException("Could not load the category.", e);
        }
    }

    @Override
    public List<Category> findAll() {
        return search("");
    }

    @Override
    public List<Category> search(String keyword) {
        String sql = "SELECT category_id, category_name FROM categories "
                + "WHERE category_id LIKE ? OR category_name LIKE ? "
                + "ORDER BY category_id";
        List<Category> list = new ArrayList<Category>();
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            String pattern = likePattern(keyword);
            ps.setString(1, pattern);
            ps.setString(2, pattern);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
            }
        } catch (SQLException e) {
            throw new DaoException("Could not load the categories.", e);
        }
        return list;
    }

    @Override
    public String peekNextId() {
        return peekId(ID_PREFIX, ID_DIGITS);
    }

    @Override
    public List<LookupItem> findLookup() {
        String sql = "SELECT category_id, category_name FROM categories ORDER BY category_name";
        List<LookupItem> list = new ArrayList<LookupItem>();
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(new LookupItem(rs.getString("category_id"), rs.getString("category_name")));
            }
        } catch (SQLException e) {
            throw new DaoException("Could not load the category list.", e);
        }
        return list;
    }

    private Category mapRow(ResultSet rs) throws SQLException {
        return new Category(rs.getString("category_id"), rs.getString("category_name"));
    }

    // Turns a duplicate-name error into a friendly message; anything else is a DaoException.
    private RuntimeException translate(SQLException e, String name, String action) {
        if (isDuplicateKey(e, "uq_category_name")) {
            return new BusinessRuleException("A category named \"" + name + "\" already exists.", "name");
        }
        return new DaoException("Could not " + action + " the category.", e);
    }
}
