package com.scheduleopt.dao;

import com.scheduleopt.db.DatabaseManager;
import com.scheduleopt.model.User;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Time;
import java.sql.Timestamp;
import java.time.LocalTime;

/**
 * JDBC Data Access Object for user registration, lookup, and schedule preferences.
 */
public class UserDAO {
    private final DatabaseManager db;

    public UserDAO(DatabaseManager db) {
        this.db = db;
    }

    public User createUser(User user) throws SQLException {
        String sql = "INSERT INTO users (full_name, username, email, password_hash, salt, work_start_time, work_end_time) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?)";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, user.getFullName());
            ps.setString(2, user.getUsername());
            ps.setString(3, user.getEmail());
            ps.setString(4, user.getPasswordHash());
            ps.setString(5, user.getSalt());
            ps.setTime(6, Time.valueOf(user.getWorkStartTime() != null ? user.getWorkStartTime() : LocalTime.of(9, 0)));
            ps.setTime(7, Time.valueOf(user.getWorkEndTime() != null ? user.getWorkEndTime() : LocalTime.of(21, 0)));
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) {
                    user.setId(rs.getInt(1));
                }
            }
        }
        return user;
    }

    public User findByUsernameOrEmail(String identifier) throws SQLException {
        String sql = "SELECT id, full_name, username, email, password_hash, salt, work_start_time, work_end_time, created_at "
                + "FROM users WHERE username = ? OR email = ? LIMIT 1";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, identifier);
            ps.setString(2, identifier);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return mapRow(rs);
                }
            }
        }
        return null;
    }

    public User findById(int userId) throws SQLException {
        String sql = "SELECT id, full_name, username, email, password_hash, salt, work_start_time, work_end_time, created_at "
                + "FROM users WHERE id = ?";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return mapRow(rs);
                }
            }
        }
        return null;
    }

    public boolean existsByUsername(String username) throws SQLException {
        String sql = "SELECT 1 FROM users WHERE username = ? LIMIT 1";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, username);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    public boolean existsByEmail(String email) throws SQLException {
        String sql = "SELECT 1 FROM users WHERE email = ? LIMIT 1";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, email);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    public int countUsers() throws SQLException {
        String sql = "SELECT COUNT(*) FROM users";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getInt(1) : 0;
        }
    }

    public boolean updateWorkHours(int userId, LocalTime workStart, LocalTime workEnd) throws SQLException {
        String sql = "UPDATE users SET work_start_time = ?, work_end_time = ? WHERE id = ?";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setTime(1, Time.valueOf(workStart));
            ps.setTime(2, Time.valueOf(workEnd));
            ps.setInt(3, userId);
            return ps.executeUpdate() > 0;
        }
    }

    private User mapRow(ResultSet rs) throws SQLException {
        User user = new User();
        user.setId(rs.getInt("id"));
        user.setFullName(rs.getString("full_name"));
        user.setUsername(rs.getString("username"));
        user.setEmail(rs.getString("email"));
        user.setPasswordHash(rs.getString("password_hash"));
        user.setSalt(rs.getString("salt"));
        Time start = rs.getTime("work_start_time");
        Time end = rs.getTime("work_end_time");
        user.setWorkStartTime(start != null ? start.toLocalTime() : LocalTime.of(9, 0));
        user.setWorkEndTime(end != null ? end.toLocalTime() : LocalTime.of(21, 0));
        Timestamp created = rs.getTimestamp("created_at");
        if (created != null) {
            user.setCreatedAt(created.toLocalDateTime());
        }
        return user;
    }
}
