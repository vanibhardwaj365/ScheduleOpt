package com.scheduleopt.config;

import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Properties;

/**
 * Loads application and MySQL configuration from db.properties.
 */
public class AppConfig {
    private static final String DEFAULT_DB_URL =
            "jdbc:mysql://localhost:3306/schedule_opt_db?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Kolkata";
    private static final String DEFAULT_DB_USER = "root";
    private static final String DEFAULT_DB_PASSWORD = "";
    private static final int DEFAULT_SERVER_PORT = 8080;

    private final String dbUrl;
    private final String dbUser;
    private final String dbPassword;
    private final int serverPort;
    private final boolean autoInit;

    public AppConfig() {
        Properties props = new Properties();
        Path configPath = Paths.get("db.properties");
        if (Files.exists(configPath)) {
            try (InputStream in = new FileInputStream(configPath.toFile())) {
                props.load(in);
            } catch (IOException e) {
                System.err.println("Warning: Could not read db.properties, using defaults: " + e.getMessage());
            }
        }
        this.dbUrl = props.getProperty("db.url", DEFAULT_DB_URL).trim();
        this.dbUser = props.getProperty("db.user", DEFAULT_DB_USER).trim();
        this.dbPassword = props.getProperty("db.password", DEFAULT_DB_PASSWORD);
        this.serverPort = parsePort(props.getProperty("server.port"), DEFAULT_SERVER_PORT);
        this.autoInit = Boolean.parseBoolean(props.getProperty("db.autoInit", "true").trim());
    }

    private int parsePort(String raw, int fallback) {
        if (raw == null || raw.trim().isEmpty()) {
            return fallback;
        }
        try {
            int parsed = Integer.parseInt(raw.trim());
            return (parsed > 0 && parsed <= 65535) ? parsed : fallback;
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    public String getDbUrl() {
        return dbUrl;
    }

    public String getDbUser() {
        return dbUser;
    }

    public String getDbPassword() {
        return dbPassword;
    }

    public int getServerPort() {
        return serverPort;
    }

    public boolean isAutoInit() {
        return autoInit;
    }
}
