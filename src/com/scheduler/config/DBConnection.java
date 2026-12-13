package com.scheduler.config;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Properties;

public class DBConnection {
    private static Properties properties = new Properties();
    private static boolean driverLoaded = false;
    private static boolean schemaInitialized = false;

    static {
        loadProperties();
        loadDriver();
    }

    private static void loadProperties() {
        File file = new File("db.properties");
        if (file.exists()) {
            try (InputStream input = new FileInputStream(file)) {
                properties.load(input);
                System.out.println("[DB] Loaded configuration from db.properties");
            } catch (Exception e) {
                System.err.println("[DB Warning] Failed to read db.properties, using defaults: " + e.getMessage());
            }
        } else {
            System.out.println("[DB] db.properties not found in working dir, using defaults.");
        }
    }

    private static void loadDriver() {
        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
            driverLoaded = true;
            System.out.println("[DB] MySQL JDBC Driver successfully loaded.");
        } catch (ClassNotFoundException e) {
            System.err.println("[DB ERROR] MySQL JDBC Driver not found in classpath!");
            System.err.println("[DB ERROR] Make sure mysql-connector-j.jar is in the lib/ folder.");
        }
    }

    public static String getProperty(String key, String defaultValue) {
        return properties.getProperty(key, defaultValue);
    }

    public static Connection getConnection() throws SQLException {
        if (!driverLoaded) {
            loadDriver();
        }

        String url = getProperty("db.url", "jdbc:mysql://localhost:3306/schedule_optimizer_db?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC");
        String user = getProperty("db.user", "root");
        String pass = getProperty("db.password", "root");

        try {
            return DriverManager.getConnection(url, user, pass);
        } catch (SQLException e) {
            // If the database does not exist yet (error 1049: Unknown database), try to bootstrap it!
            if (e.getErrorCode() == 1049 || e.getMessage().contains("Unknown database")) {
                System.out.println("[DB] Database does not exist yet. Attempting auto-creation...");
                bootstrapDatabase();
                return DriverManager.getConnection(url, user, pass);
            }
            throw e;
        }
    }

    /**
     * Attempts to create the database and tables automatically on first run
     */
    public static synchronized void initializeDatabase() {
        if (schemaInitialized) return;
        try {
            bootstrapDatabase();
            schemaInitialized = true;
        } catch (Exception e) {
            System.err.println("[DB Warning] Database auto-bootstrap check: " + e.getMessage());
        }
    }

    private static boolean hasTasks(Statement stmt) throws SQLException {
        try (var rs = stmt.executeQuery("SELECT 1 FROM tasks LIMIT 1")) {
            return rs.next();
        }
    }

    private static void bootstrapDatabase() {
        String host = getProperty("db.host", "localhost");
        String port = getProperty("db.port", "3306");
        String user = getProperty("db.user", "root");
        String pass = getProperty("db.password", "root");
        String baseUrl = "jdbc:mysql://" + host + ":" + port + "/?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC";

        try (Connection rootConn = DriverManager.getConnection(baseUrl, user, pass);
             Statement stmt = rootConn.createStatement()) {

            // database.sql is the single source of the schema
            String script = Files.readString(Path.of("database.sql")).replaceAll("(?m)^\\s*--.*$", "");
            for (String sql : script.split(";\\s*(\\r?\\n|$)")) {
                if (sql.isBlank()) continue;
                // Sample tasks go only into an empty table, so deleted ones stay deleted
                if (sql.contains("INSERT IGNORE INTO tasks") && hasTasks(stmt)) continue;
                stmt.execute(sql);
            }

            System.out.println("[DB] Database and tables verified / initialized successfully.");
        } catch (SQLException | IOException e) {
            System.err.println("[DB Initialization Notice] Could not auto-bootstrap MySQL tables: " + e.getMessage());
            System.err.println("[DB Tip] If you haven't started MySQL yet, please start MySQL service and run database.sql.");
        }
    }
}
