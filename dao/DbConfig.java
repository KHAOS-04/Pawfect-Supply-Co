package pawfectsupplyco.dao;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import java.io.IOException;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Properties;
import pawfectsupplyco.util.DaoException;

/**
 * Creates and holds the ONE HikariCP connection pool used by the whole app.
 *
 * Why a pool: opening a new MySQL connection is slow. HikariCP opens a few
 * connections once and lends them out. When a DAO calls close() on a pooled
 * connection, it is not really closed; it goes back to the pool for reuse.
 *
 * Settings are read from src/db.properties (classpath "/db.properties").
 */
public final class DbConfig {

    private static final String PROPERTIES_FILE = "/db.properties";

    // Defaults used only when a key is missing from db.properties.
    private static final String DEFAULT_URL =
            "jdbc:mysql://localhost:3306/pawfect_supply_db?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Manila";
    private static final String DEFAULT_DRIVER = "com.mysql.cj.jdbc.Driver";

    private static HikariDataSource dataSource;   // the single shared pool
    private static boolean shutdownHookAdded = false;

    private DbConfig() {
        // static helper class, never instantiated
    }

    /** Borrows a connection from the pool. Always use it in try-with-resources so it goes back. */
    public static Connection getConnection() throws SQLException {
        return getDataSource().getConnection();
    }

    /**
     * Used by main.java at startup: borrows one connection and returns it.
     * Throws DaoException with a readable message if the database cannot be reached.
     */
    public static void testConnection() {
        try (Connection conn = getConnection()) {
            if (!conn.isValid(3)) {
                throw new DaoException("The database connection is not valid.");
            }
        } catch (SQLException e) {
            throw new DaoException("Could not connect to the database: " + firstLine(e.getMessage()), e);
        }
    }

    /** Closes the pool. Called automatically when the app exits. */
    public static synchronized void shutdown() {
        if (dataSource != null && !dataSource.isClosed()) {
            dataSource.close();
        }
        dataSource = null;
    }

    // Creates the pool the first time it is needed (lazy singleton).
    private static synchronized HikariDataSource getDataSource() {
        if (dataSource == null) {
            dataSource = createDataSource();
            if (!shutdownHookAdded) {
                // Close the pool cleanly when the JVM exits (window closed, System.exit).
                Runtime.getRuntime().addShutdownHook(new Thread(new Runnable() {
                    @Override
                    public void run() {
                        shutdown();
                    }
                }, "pawfect-db-shutdown"));
                shutdownHookAdded = true;
            }
        }
        return dataSource;
    }

    private static HikariDataSource createDataSource() {
        Properties props = loadProperties();

        HikariConfig config = new HikariConfig();
        config.setPoolName("PawfectPool");
        config.setJdbcUrl(props.getProperty("jdbcUrl", DEFAULT_URL));
        config.setUsername(props.getProperty("username", "root"));
        config.setPassword(props.getProperty("password", ""));
        config.setMaximumPoolSize(readInt(props, "maximumPoolSize", 5));
        config.setMinimumIdle(readInt(props, "minimumIdle", 1));
        config.setConnectionTimeout(readInt(props, "connectionTimeout", 10000));

        // Prepared-statement cache: the driver remembers parsed SQL, so repeated queries are faster.
        config.addDataSourceProperty("cachePrepStmts", props.getProperty("cachePrepStmts", "true"));
        config.addDataSourceProperty("prepStmtCacheSize", props.getProperty("prepStmtCacheSize", "250"));
        config.addDataSourceProperty("prepStmtCacheSqlLimit", props.getProperty("prepStmtCacheSqlLimit", "2048"));
        config.addDataSourceProperty("useServerPrepStmts", props.getProperty("useServerPrepStmts", "true"));

        try {
            config.setDriverClassName(props.getProperty("driverClassName", DEFAULT_DRIVER));
        } catch (RuntimeException e) {
            throw new DaoException("The MySQL driver was not found. Add mysql-connector-j-8.0.33.jar "
                    + "in Project Properties > Libraries.", e);
        }

        try {
            // Opens the first connection right away, so a wrong URL/password fails here.
            return new HikariDataSource(config);
        } catch (RuntimeException e) {
            throw new DaoException("Could not connect to the database: " + rootMessage(e), e);
        }
    }

    private static Properties loadProperties() {
        Properties props = new Properties();
        try (InputStream in = DbConfig.class.getResourceAsStream(PROPERTIES_FILE)) {
            if (in == null) {
                throw new DaoException("db.properties was not found. It must be in the src folder "
                        + "(src/db.properties). Do Clean and Build after adding it.");
            }
            props.load(in);
        } catch (IOException e) {
            throw new DaoException("db.properties could not be read.", e);
        }
        return props;
    }

    private static int readInt(Properties props, String key, int defaultValue) {
        String value = props.getProperty(key);
        if (value == null || value.trim().isEmpty()) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException e) {
            throw new DaoException("db.properties: " + key + " must be a whole number.", e);
        }
    }

    // The deepest cause usually has the useful text (e.g. "Unknown database 'pawfect_supply_db'").
    private static String rootMessage(Throwable e) {
        Throwable t = e;
        while (t.getCause() != null && t.getCause() != t) {
            t = t.getCause();
        }
        return firstLine(t.getMessage());
    }

    private static String firstLine(String text) {
        if (text == null) {
            return "unknown error";
        }
        int newLine = text.indexOf('\n');
        return newLine >= 0 ? text.substring(0, newLine).trim() : text.trim();
    }
}
