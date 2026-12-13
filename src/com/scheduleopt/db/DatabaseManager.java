package com.scheduleopt.db;

import com.scheduleopt.config.AppConfig;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Manages JDBC connections to MySQL and ensures required tables exist.
 */
public class DatabaseManager {
    private final AppConfig config;

    static {
        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException("MySQL JDBC driver not found in classpath", e);
        }
    }

    public DatabaseManager(AppConfig config) {
        this.config = config;
    }

    public Connection getConnection() throws SQLException {
        return DriverManager.getConnection(config.getDbUrl(), config.getDbUser(), config.getDbPassword());
    }

    public boolean testConnection() {
        try (Connection conn = getConnection()) {
            return conn != null && !conn.isClosed();
        } catch (SQLException e) {
            return false;
        }
    }

    /**
     * Automatically creates the database and tables if db.autoInit=true.
     */
    public void initializeSchemaIfEnabled() throws SQLException {
        if (!config.isAutoInit()) {
            return;
        }
        ensureDatabaseExists();
        try (Connection conn = getConnection(); Statement stmt = conn.createStatement()) {
            stmt.executeUpdate(
                    "CREATE TABLE IF NOT EXISTS users ("
                    + "id INT AUTO_INCREMENT PRIMARY KEY, "
                    + "full_name VARCHAR(100) NOT NULL, "
                    + "username VARCHAR(50) NOT NULL UNIQUE, "
                    + "email VARCHAR(120) NOT NULL UNIQUE, "
                    + "password_hash VARCHAR(128) NOT NULL, "
                    + "salt VARCHAR(64) NOT NULL, "
                    + "work_start_time TIME NOT NULL DEFAULT '09:00:00', "
                    + "work_end_time TIME NOT NULL DEFAULT '21:00:00', "
                    + "created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP"
                    + ") ENGINE=InnoDB");

            stmt.executeUpdate(
                    "CREATE TABLE IF NOT EXISTS tasks ("
                    + "id INT AUTO_INCREMENT PRIMARY KEY, "
                    + "user_id INT NOT NULL, "
                    + "title VARCHAR(150) NOT NULL, "
                    + "description TEXT, "
                    + "category VARCHAR(50) NOT NULL DEFAULT 'General', "
                    + "priority ENUM('HIGH', 'MEDIUM', 'LOW') NOT NULL DEFAULT 'MEDIUM', "
                    + "deadline DATETIME NOT NULL, "
                    + "estimated_minutes INT NOT NULL DEFAULT 30, "
                    + "status ENUM('PENDING', 'COMPLETED') NOT NULL DEFAULT 'PENDING', "
                    + "completed_at DATETIME NULL, "
                    + "created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP, "
                    + "updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP, "
                    + "CONSTRAINT fk_tasks_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE, "
                    + "INDEX idx_tasks_user_status (user_id, status), "
                    + "INDEX idx_tasks_deadline (deadline)"
                    + ") ENGINE=InnoDB");

            stmt.executeUpdate(
                    "CREATE TABLE IF NOT EXISTS schedules ("
                    + "id INT AUTO_INCREMENT PRIMARY KEY, "
                    + "user_id INT NOT NULL, "
                    + "schedule_date DATE NOT NULL, "
                    + "work_start TIME NOT NULL, "
                    + "work_end TIME NOT NULL, "
                    + "total_tasks INT NOT NULL DEFAULT 0, "
                    + "scheduled_minutes INT NOT NULL DEFAULT 0, "
                    + "overflow_tasks INT NOT NULL DEFAULT 0, "
                    + "generated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP, "
                    + "CONSTRAINT fk_schedules_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE, "
                    + "UNIQUE KEY uk_user_schedule_date (user_id, schedule_date)"
                    + ") ENGINE=InnoDB");

            stmt.executeUpdate(
                    "CREATE TABLE IF NOT EXISTS schedule_items ("
                    + "id INT AUTO_INCREMENT PRIMARY KEY, "
                    + "schedule_id INT NOT NULL, "
                    + "task_id INT NOT NULL, "
                    + "slot_order INT NOT NULL, "
                    + "planned_start TIME NULL, "
                    + "planned_end TIME NULL, "
                    + "optimization_score DOUBLE NOT NULL DEFAULT 0.0, "
                    + "is_overflow TINYINT(1) NOT NULL DEFAULT 0, "
                    + "status_note VARCHAR(255) NULL, "
                    + "CONSTRAINT fk_items_schedule FOREIGN KEY (schedule_id) REFERENCES schedules(id) ON DELETE CASCADE, "
                    + "CONSTRAINT fk_items_task FOREIGN KEY (task_id) REFERENCES tasks(id) ON DELETE CASCADE, "
                    + "INDEX idx_items_schedule_order (schedule_id, slot_order)"
                    + ") ENGINE=InnoDB");
        }
    }

    private void ensureDatabaseExists() throws SQLException {
        String url = config.getDbUrl();
        int slashIdx = url.indexOf('/', "jdbc:mysql://".length());
        if (slashIdx < 0) {
            return;
        }
        int queryIdx = url.indexOf('?', slashIdx);
        String dbName = (queryIdx > slashIdx)
                ? url.substring(slashIdx + 1, queryIdx)
                : url.substring(slashIdx + 1);
        if (dbName.isEmpty() || !dbName.matches("[A-Za-z0-9_]+")) {
            return;
        }
        String serverUrl = url.substring(0, slashIdx + 1)
                + (queryIdx >= 0 ? url.substring(queryIdx) : "");

        try (Connection conn = DriverManager.getConnection(serverUrl, config.getDbUser(), config.getDbPassword());
             Statement stmt = conn.createStatement()) {
            stmt.executeUpdate(
                    "CREATE DATABASE IF NOT EXISTS `" + dbName + "` CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci");
        }
    }
}
