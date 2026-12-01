package pawfectsupplyco.dao.impl;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import pawfectsupplyco.dao.BaseDao;
import pawfectsupplyco.dao.StockDao;
import pawfectsupplyco.model.InventoryItem;
import pawfectsupplyco.model.StockMovement;
import pawfectsupplyco.util.DaoException;

/**
 * Read-only stock queries. This class never changes stock.
 * The stock status (In / Low / Out of Stock) comes from the v_inventory_status view,
 * so it is computed in ONE place and every screen agrees.
 */
public class StockDaoImpl extends BaseDao implements StockDao {

    private static final String SELECT_INVENTORY =
            "SELECT product_id, product_name, category_name, current_stock, reorder_level, stock_status "
            + "FROM v_inventory_status ";

    @Override
    public List<InventoryItem> findInventory(String categoryIdOrNull, String statusOrNull, String keyword) {
        String sql = SELECT_INVENTORY
                + "WHERE (? IS NULL OR category_id = ?) "
                + "AND (? IS NULL OR stock_status = ?) "
                + "AND (product_id LIKE ? OR product_name LIKE ?) "
                + "ORDER BY product_id";
        List<InventoryItem> list = new ArrayList<InventoryItem>();
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            String pattern = likePattern(keyword);
            ps.setString(1, categoryIdOrNull);
            ps.setString(2, categoryIdOrNull);
            ps.setString(3, statusOrNull);
            ps.setString(4, statusOrNull);
            ps.setString(5, pattern);
            ps.setString(6, pattern);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapInventory(rs));
                }
            }
        } catch (SQLException e) {
            throw new DaoException("Could not load the inventory.", e);
        }
        return list;
    }

    @Override
    public int getAvailableStock(String productId) {
        String sql = "SELECT current_stock FROM products WHERE product_id = ?";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, productId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt("current_stock") : 0;
            }
        } catch (SQLException e) {
            throw new DaoException("Could not read the stock.", e);
        }
    }

    @Override
    public List<StockMovement> findMovements(String productId) {
        String sql = "SELECT movement_id, product_id, movement_date, movement_type, quantity_change, "
                + "quantity_before, quantity_after, reason, employee_name "
                + "FROM v_stock_card WHERE product_id = ? "
                + "ORDER BY movement_date DESC, movement_id DESC";
        List<StockMovement> list = new ArrayList<StockMovement>();
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, productId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    StockMovement m = new StockMovement();
                    m.setMovementId(rs.getLong("movement_id"));
                    m.setProductId(rs.getString("product_id"));
                    m.setMovementDate(rs.getTimestamp("movement_date").toLocalDateTime());
                    m.setMovementType(rs.getString("movement_type"));
                    m.setQuantityChange(rs.getInt("quantity_change"));
                    m.setQuantityBefore(rs.getInt("quantity_before"));
                    m.setQuantityAfter(rs.getInt("quantity_after"));
                    m.setReason(rs.getString("reason"));
                    m.setEmployeeName(rs.getString("employee_name"));
                    list.add(m);
                }
            }
        } catch (SQLException e) {
            throw new DaoException("Could not load the stock movements.", e);
        }
        return list;
    }

    @Override
    public Map<String, Integer> getDashboardCounts() {
        // SUM(condition) counts the rows where the condition is true (1) - works on MySQL and MariaDB.
        String sql = "SELECT COUNT(*) AS total, "
                + "COALESCE(SUM(stock_status = 'In Stock'), 0) AS in_stock, "
                + "COALESCE(SUM(stock_status = 'Low Stock'), 0) AS low_stock, "
                + "COALESCE(SUM(stock_status = 'Out of Stock'), 0) AS out_of_stock "
                + "FROM v_inventory_status";
        Map<String, Integer> counts = new LinkedHashMap<String, Integer>();
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            rs.next();
            counts.put("Total", rs.getInt("total"));
            counts.put(InventoryItem.IN_STOCK, rs.getInt("in_stock"));
            counts.put(InventoryItem.LOW_STOCK, rs.getInt("low_stock"));
            counts.put(InventoryItem.OUT_OF_STOCK, rs.getInt("out_of_stock"));
        } catch (SQLException e) {
            throw new DaoException("Could not count the products.", e);
        }
        return counts;
    }

    @Override
    public List<InventoryItem> findLowStock(int limit) {
        // Only Active products: an Inactive product will not be re-ordered, so it needs no alert.
        String sql = SELECT_INVENTORY
                + "WHERE product_status = 'Active' AND stock_status IN ('Low Stock', 'Out of Stock') "
                + "ORDER BY current_stock ASC, product_id ASC LIMIT ?";
        List<InventoryItem> list = new ArrayList<InventoryItem>();
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, limit);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapInventory(rs));
                }
            }
        } catch (SQLException e) {
            throw new DaoException("Could not load the low stock alerts.", e);
        }
        return list;
    }

    @Override
    public Map<String, Integer> getStatusSummary() {
        Map<String, Integer> units = new LinkedHashMap<String, Integer>();
        units.put(InventoryItem.IN_STOCK, 0);
        units.put(InventoryItem.LOW_STOCK, 0);
        units.put(InventoryItem.OUT_OF_STOCK, 0);
        String sql = "SELECT stock_status, SUM(current_stock) AS units FROM v_inventory_status GROUP BY stock_status";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                units.put(rs.getString("stock_status"), rs.getInt("units"));
            }
        } catch (SQLException e) {
            throw new DaoException("Could not load the inventory summary.", e);
        }
        return units;
    }

    private InventoryItem mapInventory(ResultSet rs) throws SQLException {
        InventoryItem item = new InventoryItem();
        item.setProductId(rs.getString("product_id"));
        item.setProductName(rs.getString("product_name"));
        item.setCategoryName(rs.getString("category_name"));
        item.setCurrentStock(rs.getInt("current_stock"));
        item.setReorderLevel(rs.getInt("reorder_level"));
        item.setStockStatus(rs.getString("stock_status"));
        return item;
    }
}
