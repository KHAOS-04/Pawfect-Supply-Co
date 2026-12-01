package pawfectsupplyco.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import pawfectsupplyco.util.DaoException;

/**
 * Parent class of every DAO. Gives each DAO:
 *  - getConnection() from the shared HikariCP pool (DbConfig)
 *  - small transaction helpers
 *  - quiet close helpers
 *  - ID generation from the id_sequences table
 *  - helpers that recognise common MySQL error codes
 *
 * Standard pattern for a method that changes more than one table:
 *
 *   Connection conn = null;
 *   try {
 *       conn = getConnection();
 *       beginTransaction(conn);
 *       ... several PreparedStatements ...
 *       commit(conn);
 *   } catch (SQLException e) {
 *       rollbackQuietly(conn);
 *       throw new DaoException("Could not save ...", e);
 *   } catch (RuntimeException e) {      // e.g. BusinessRuleException thrown inside
 *       rollbackQuietly(conn);
 *       throw e;
 *   } finally {
 *       restoreAutoCommit(conn);
 *       closeQuietly(conn);             // returns the connection to the pool
 *   }
 */
public abstract class BaseDao {

    // MySQL / MariaDB error codes we translate into friendly exceptions.
    protected static final int ER_DUP_ENTRY = 1062;            // UNIQUE key violated
    protected static final int ER_ROW_IS_REFERENCED = 1451;    // delete blocked by a foreign key
    protected static final int ER_NO_REFERENCED_ROW = 1452;    // foreign key points to nothing
    protected static final int ER_CHECK_MYSQL = 3819;          // CHECK failed (MySQL 8)
    protected static final int ER_CHECK_MARIADB = 4025;        // CHECK failed (MariaDB)

    /** Borrows a connection from the HikariCP pool. */
    protected Connection getConnection() throws SQLException {
        return DbConfig.getConnection();
    }

    // ------------------------------------------------------------------
    // Transactions
    // ------------------------------------------------------------------

    /** Turns off auto-commit so the next statements succeed or fail together. */
    protected static void beginTransaction(Connection conn) throws SQLException {
        conn.setAutoCommit(false);
    }

    protected static void commit(Connection conn) throws SQLException {
        conn.commit();
    }

    /** Undoes everything since beginTransaction. Never throws, so it is safe in a catch block. */
    protected static void rollbackQuietly(Connection conn) {
        if (conn == null) {
            return;
        }
        try {
            conn.rollback();
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    /** Puts the connection back to auto-commit before it returns to the pool. */
    protected static void restoreAutoCommit(Connection conn) {
        if (conn == null) {
            return;
        }
        try {
            conn.setAutoCommit(true);
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    /** Closes a Connection, Statement or ResultSet without throwing. */
    protected static void closeQuietly(AutoCloseable resource) {
        if (resource == null) {
            return;
        }
        try {
            resource.close();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    // ------------------------------------------------------------------
    // ID generation (CAT-001, PRD-001, PO-2026-0001, ...)
    // ------------------------------------------------------------------

    /**
     * Reserves the next ID for a prefix. MUST be called inside the same
     * transaction that inserts the new record: the row lock (FOR UPDATE)
     * makes a second user wait, so two records never get the same ID,
     * and a rollback also gives the number back.
     *
     * Example: generateId(conn, "PO-2026", 4) returns "PO-2026-0007".
     */
    protected static String generateId(Connection conn, String prefix, int digits) throws SQLException {
        // Create the counter row if this prefix is new (e.g. first PO of a new year).
        String ensureSql = "INSERT INTO id_sequences (prefix, last_value) VALUES (?, 0) "
                + "ON DUPLICATE KEY UPDATE last_value = last_value";
        try (PreparedStatement ps = conn.prepareStatement(ensureSql)) {
            ps.setString(1, prefix);
            ps.executeUpdate();
        }

        int next;
        String lockSql = "SELECT last_value FROM id_sequences WHERE prefix = ? FOR UPDATE";
        try (PreparedStatement ps = conn.prepareStatement(lockSql)) {
            ps.setString(1, prefix);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                next = rs.getInt("last_value") + 1;
            }
        }

        String updateSql = "UPDATE id_sequences SET last_value = ? WHERE prefix = ?";
        try (PreparedStatement ps = conn.prepareStatement(updateSql)) {
            ps.setInt(1, next);
            ps.setString(2, prefix);
            ps.executeUpdate();
        }
        return formatId(prefix, next, digits);
    }

    /**
     * Shows what the next ID WILL probably be, without reserving it.
     * Used only to fill the read-only ID fields on the forms. The real ID
     * is assigned by generateId when saving.
     */
    protected String peekId(String prefix, int digits) {
        String sql = "SELECT last_value FROM id_sequences WHERE prefix = ?";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, prefix);
            try (ResultSet rs = ps.executeQuery()) {
                int last = rs.next() ? rs.getInt("last_value") : 0;
                return formatId(prefix, last + 1, digits);
            }
        } catch (SQLException e) {
            throw new DaoException("Could not read the next ID.", e);
        }
    }

    /** formatId("CAT", 7, 3) returns "CAT-007". */
    protected static String formatId(String prefix, int number, int digits) {
        return prefix + "-" + String.format("%0" + digits + "d", number);
    }

    // ------------------------------------------------------------------
    // Error code helpers
    // ------------------------------------------------------------------

    protected static boolean isDuplicateKey(SQLException e) {
        return e.getErrorCode() == ER_DUP_ENTRY;
    }

    /**
     * True when a specific UNIQUE key was violated, e.g. "uq_product_name".
     * MySQL and MariaDB both put the key name in the error message.
     */
    protected static boolean isDuplicateKey(SQLException e, String keyName) {
        return isDuplicateKey(e) && e.getMessage() != null && e.getMessage().contains(keyName);
    }

    protected static boolean isRowReferenced(SQLException e) {
        return e.getErrorCode() == ER_ROW_IS_REFERENCED;
    }

    /** A foreign key points to a row that does not exist (e.g. the category was just deleted). */
    protected static boolean isMissingParent(SQLException e) {
        return e.getErrorCode() == ER_NO_REFERENCED_ROW;
    }

    /**
     * Turns search text into a LIKE pattern that matches anywhere: "dog" -> "%dog%".
     * % and _ typed by the user are escaped so they are searched literally.
     * An empty keyword gives "%%", which matches every row.
     */
    protected static String likePattern(String keyword) {
        String k = keyword == null ? "" : keyword.trim();
        k = k.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
        return "%" + k + "%";
    }

    protected static boolean isCheckViolation(SQLException e) {
        return e.getErrorCode() == ER_CHECK_MYSQL || e.getErrorCode() == ER_CHECK_MARIADB;
    }
}
