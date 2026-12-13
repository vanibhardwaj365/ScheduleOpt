package com.scheduleopt.dao;

import com.scheduleopt.db.DatabaseManager;
import com.scheduleopt.model.Priority;
import com.scheduleopt.model.Task;
import com.scheduleopt.model.TaskStatus;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * JDBC Data Access Object for managing user tasks in MySQL.
 */
public class TaskDAO {
    private final DatabaseManager db;

    public TaskDAO(DatabaseManager db) {
        this.db = db;
    }

    public Task createTask(Task task) throws SQLException {
        String sql = "INSERT INTO tasks (user_id, title, description, category, priority, deadline, estimated_minutes, status) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, task.getUserId());
            ps.setString(2, task.getTitle());
            ps.setString(3, task.getDescription());
            ps.setString(4, task.getCategory());
            ps.setString(5, task.getPriority().name());
            ps.setTimestamp(6, Timestamp.valueOf(task.getDeadline()));
            ps.setInt(7, task.getEstimatedMinutes());
            ps.setString(8, task.getStatus().name());
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) {
                    task.setId(rs.getInt(1));
                }
            }
        }
        return task;
    }

    public Task findByIdAndUser(int taskId, int userId) throws SQLException {
        String sql = "SELECT id, user_id, title, description, category, priority, deadline, estimated_minutes, "
                + "status, completed_at, created_at, updated_at FROM tasks WHERE id = ? AND user_id = ?";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, taskId);
            ps.setInt(2, userId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return mapRow(rs);
                }
            }
        }
        return null;
    }

    public List<Task> findAllByUser(int userId) throws SQLException {
        String sql = "SELECT id, user_id, title, description, category, priority, deadline, estimated_minutes, "
                + "status, completed_at, created_at, updated_at FROM tasks "
                + "WHERE user_id = ? "
                + "ORDER BY FIELD(status, 'PENDING', 'COMPLETED'), deadline ASC, FIELD(priority, 'HIGH', 'MEDIUM', 'LOW')";
        List<Task> tasks = new ArrayList<>();
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    tasks.add(mapRow(rs));
                }
            }
        }
        return tasks;
    }

    public List<Task> findPendingByUser(int userId) throws SQLException {
        String sql = "SELECT id, user_id, title, description, category, priority, deadline, estimated_minutes, "
                + "status, completed_at, created_at, updated_at FROM tasks "
                + "WHERE user_id = ? AND status = 'PENDING' ORDER BY deadline ASC";
        List<Task> tasks = new ArrayList<>();
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    tasks.add(mapRow(rs));
                }
            }
        }
        return tasks;
    }

    public boolean updateTask(Task task) throws SQLException {
        String sql = "UPDATE tasks SET title = ?, description = ?, category = ?, priority = ?, "
                + "deadline = ?, estimated_minutes = ?, status = ?, completed_at = ? "
                + "WHERE id = ? AND user_id = ?";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, task.getTitle());
            ps.setString(2, task.getDescription());
            ps.setString(3, task.getCategory());
            ps.setString(4, task.getPriority().name());
            ps.setTimestamp(5, Timestamp.valueOf(task.getDeadline()));
            ps.setInt(6, task.getEstimatedMinutes());
            ps.setString(7, task.getStatus().name());
            if (task.getCompletedAt() != null) {
                ps.setTimestamp(8, Timestamp.valueOf(task.getCompletedAt()));
            } else {
                ps.setNull(8, java.sql.Types.TIMESTAMP);
            }
            ps.setInt(9, task.getId());
            ps.setInt(10, task.getUserId());
            return ps.executeUpdate() > 0;
        }
    }

    public boolean updateStatus(int taskId, int userId, TaskStatus status) throws SQLException {
        String sql = "UPDATE tasks SET status = ?, completed_at = ? WHERE id = ? AND user_id = ?";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, status.name());
            if (status == TaskStatus.COMPLETED) {
                ps.setTimestamp(2, Timestamp.valueOf(LocalDateTime.now()));
            } else {
                ps.setNull(2, java.sql.Types.TIMESTAMP);
            }
            ps.setInt(3, taskId);
            ps.setInt(4, userId);
            return ps.executeUpdate() > 0;
        }
    }

    public boolean deleteTask(int taskId, int userId) throws SQLException {
        String sql = "DELETE FROM tasks WHERE id = ? AND user_id = ?";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, taskId);
            ps.setInt(2, userId);
            return ps.executeUpdate() > 0;
        }
    }

    private Task mapRow(ResultSet rs) throws SQLException {
        Task task = new Task();
        task.setId(rs.getInt("id"));
        task.setUserId(rs.getInt("user_id"));
        task.setTitle(rs.getString("title"));
        task.setDescription(rs.getString("description"));
        task.setCategory(rs.getString("category"));
        task.setPriority(Priority.fromString(rs.getString("priority")));
        Timestamp deadline = rs.getTimestamp("deadline");
        if (deadline != null) {
            task.setDeadline(deadline.toLocalDateTime());
        }
        task.setEstimatedMinutes(rs.getInt("estimated_minutes"));
        task.setStatus(TaskStatus.fromString(rs.getString("status")));
        Timestamp completedAt = rs.getTimestamp("completed_at");
        if (completedAt != null) {
            task.setCompletedAt(completedAt.toLocalDateTime());
        }
        Timestamp createdAt = rs.getTimestamp("created_at");
        if (createdAt != null) {
            task.setCreatedAt(createdAt.toLocalDateTime());
        }
        Timestamp updatedAt = rs.getTimestamp("updated_at");
        if (updatedAt != null) {
            task.setUpdatedAt(updatedAt.toLocalDateTime());
        }
        return task;
    }
}
