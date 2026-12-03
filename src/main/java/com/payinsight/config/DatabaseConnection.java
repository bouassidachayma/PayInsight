package com.payinsight.config;

import java.io.IOException;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

/**
 * Opens JDBC connections to MySQL.
 *
 * Credentials are never stored in the source code. Each setting is looked up, in order, in:
 *   1. an environment variable   (PAYINSIGHT_DB_URL, PAYINSIGHT_DB_USER, PAYINSIGHT_DB_PASSWORD)
 *   2. a Java system property    (-Dpayinsight.db.url, -Dpayinsight.db.user, -Dpayinsight.db.password)
 *   3. the file db.properties on the classpath (src/main/resources/db.properties, ignored by git)
 *   4. a default value (local MySQL, user "root", empty password)
 */
public final class DatabaseConnection {

    private static final String DEFAULT_URL =
            "jdbc:mysql://localhost:3306/payinsight?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC";
    private static final String DEFAULT_USER = "root";
    private static final String DEFAULT_PASSWORD = "";

    private static final Properties FILE_PROPERTIES = loadFileProperties();

    private DatabaseConnection() {
    }

    public static Connection getConnection() throws SQLException {
        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
        } catch (ClassNotFoundException e) {
            throw new SQLException("MySQL JDBC driver not found on the classpath.", e);
        }
        return DriverManager.getConnection(
                setting("URL", "url", DEFAULT_URL),
                setting("USER", "user", DEFAULT_USER),
                setting("PASSWORD", "password", DEFAULT_PASSWORD));
    }

    /** Returns true when a connection can be opened (used by tests to skip database tests). */
    public static boolean isAvailable() {
        try (Connection ignored = getConnection()) {
            return true;
        } catch (SQLException e) {
            return false;
        }
    }

    private static String setting(String envSuffix, String key, String defaultValue) {
        String value = System.getenv("PAYINSIGHT_DB_" + envSuffix);
        if (value == null) {
            value = System.getProperty("payinsight.db." + key);
        }
        if (value == null) {
            value = FILE_PROPERTIES.getProperty(key);
        }
        return value != null ? value : defaultValue;
    }

    private static Properties loadFileProperties() {
        Properties properties = new Properties();
        try (InputStream in = DatabaseConnection.class.getClassLoader().getResourceAsStream("db.properties")) {
            if (in != null) {
                properties.load(in);
            }
        } catch (IOException e) {
            // fall back to defaults
        }
        return properties;
    }
}
