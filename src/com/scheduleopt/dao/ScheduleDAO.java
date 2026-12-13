package com.scheduleopt.dao;

import com.scheduleopt.db.DatabaseManager;
import com.scheduleopt.model.Priority;
import com.scheduleopt.model.Schedule;
import com.scheduleopt.model.ScheduleItem;
import com.scheduleopt.model.TaskStatus;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Time;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * JDBC Data Access Object for storing and retrieving generated daily schedules.
 */
public class ScheduleDAO {
    private final DatabaseManager db;

    public ScheduleDAO(DatabaseManager db) {
        this.db = db;
    }

    public Schedule saveSchedule(Schedule schedule) throws SQLException {
        String findSql = "SELECT id FROM schedules WHERE user_id = ? AND schedule_date = ?";
        String insertSql = "INSERT INTO schedules (user_id, schedule_date, work_start, work_end, total_tasks, scheduled_minutes, overflow_tasks) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?)";
        String updateSql = "UPDATE schedules SET work_start = ?, work_end = ?, total_tasks = ?, scheduled_minutes = ?, overflow_tasks = ? "
                + "WHERE id = ?";
        String deleteItemsSql = "DELETE FROM schedule_items WHERE schedule_id = ?";
        String insertItemSql = "INSERT INTO schedule_items (schedule_id, task_id, slot_order, planned_start, planned_end, optimization_score, is_overflow, status_note) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?)";

        try (Connection conn = db.getConnection()) {
            conn.setAutoCommit(false);
            try {
                int scheduleId = -1;
                try (PreparedStatement ps = conn.prepareStatement(findSql)) {
                    ps.setInt(1, schedule.getUserId());
                    ps.setDate(2, Date.valueOf(schedule.getScheduleDate()));
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) {
                            scheduleId = rs.getInt("id");
                        }
                    }
                }

                if (scheduleId == -1) {
                    try (PreparedStatement ps = conn.prepareStatement(insertSql, Statement.RETURN_GENERATED_KEYS)) {
                        ps.setInt(1, schedule.getUserId());
                        ps.setDate(2, Date.valueOf(schedule.getScheduleDate()));
                        ps.setTime(3, Time.valueOf(schedule.getWorkStart()));
                        ps.setTime(4, Time.valueOf(schedule.getWorkEnd()));
                        ps.setInt(5, schedule.getTotalTasks());
                        ps.setInt(6, schedule.getScheduledMinutes());
                        ps.setInt(7, schedule.getOverflowTasks());
                        ps.executeUpdate();
                        try (ResultSet rs = ps.getGeneratedKeys()) {
                            if (rs.next()) {
                                scheduleId = rs.getInt(1);
                            }
                        }
                    }
                } else {
                    try (PreparedStatement ps = conn.prepareStatement(updateSql)) {
                        ps.setTime(1, Time.valueOf(schedule.getWorkStart()));
                        ps.setTime(2, Time.valueOf(schedule.getWorkEnd()));
                        ps.setInt(3, schedule.getTotalTasks());
                        ps.setInt(4, schedule.getScheduledMinutes());
                        ps.setInt(5, schedule.getOverflowTasks());
                        ps.setInt(6, scheduleId);
                        ps.executeUpdate();
                    }
                    try (PreparedStatement ps = conn.prepareStatement(deleteItemsSql)) {
                        ps.setInt(1, scheduleId);
                        ps.executeUpdate();
                    }
                }

                schedule.setId(scheduleId);

                try (PreparedStatement ps = conn.prepareStatement(insertItemSql, Statement.RETURN_GENERATED_KEYS)) {
                    for (ScheduleItem item : schedule.getItems()) {
                        item.setScheduleId(scheduleId);
                        ps.setInt(1, scheduleId);
                        ps.setInt(2, item.getTaskId());
                        ps.setInt(3, item.getSlotOrder());
                        if (item.getPlannedStart() != null) {
                            ps.setTime(4, Time.valueOf(item.getPlannedStart()));
                        } else {
                            ps.setNull(4, Types.TIME);
                        }
                        if (item.getPlannedEnd() != null) {
                            ps.setTime(5, Time.valueOf(item.getPlannedEnd()));
                        } else {
                            ps.setNull(5, Types.TIME);
                        }
                        ps.setDouble(6, item.getOptimizationScore());
                        ps.setInt(7, item.isOverflow() ? 1 : 0);
                        ps.setString(8, item.getStatusNote());
                        ps.addBatch();
                    }
                    ps.executeBatch();
                }

                conn.commit();
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
        }
        return findByUserAndDate(schedule.getUserId(), schedule.getScheduleDate());
    }

    public Schedule findByUserAndDate(int userId, LocalDate date) throws SQLException {
        String sql = "SELECT id, user_id, schedule_date, work_start, work_end, total_tasks, scheduled_minutes, overflow_tasks, generated_at "
                + "FROM schedules WHERE user_id = ? AND schedule_date = ?";
        Schedule schedule = null;
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, userId);
            ps.setDate(2, Date.valueOf(date));
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    schedule = new Schedule();
                    schedule.setId(rs.getInt("id"));
                    schedule.setUserId(rs.getInt("user_id"));
                    schedule.setScheduleDate(rs.getDate("schedule_date").toLocalDate());
                    schedule.setWorkStart(rs.getTime("work_start").toLocalTime());
                    schedule.setWorkEnd(rs.getTime("work_end").toLocalTime());
                    schedule.setTotalTasks(rs.getInt("total_tasks"));
                    schedule.setScheduledMinutes(rs.getInt("scheduled_minutes"));
                    schedule.setOverflowTasks(rs.getInt("overflow_tasks"));
                    Timestamp gen = rs.getTimestamp("generated_at");
                    if (gen != null) {
                        schedule.setGeneratedAt(gen.toLocalDateTime());
                    }
                }
            }
        }
        if (schedule != null) {
            schedule.setItems(findItemsByScheduleId(schedule.getId()));
        }
        return schedule;
    }

    private List<ScheduleItem> findItemsByScheduleId(int scheduleId) throws SQLException {
        String sql = "SELECT si.id, si.schedule_id, si.task_id, si.slot_order, si.planned_start, si.planned_end, "
                + "si.optimization_score, si.is_overflow, si.status_note, "
                + "t.title, t.category, t.priority, t.deadline, t.estimated_minutes, t.status "
                + "FROM schedule_items si "
                + "JOIN tasks t ON si.task_id = t.id "
                + "WHERE si.schedule_id = ? "
                + "ORDER BY si.slot_order ASC";
        List<ScheduleItem> items = new ArrayList<>();
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, scheduleId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    ScheduleItem item = new ScheduleItem();
                    item.setId(rs.getInt("id"));
                    item.setScheduleId(rs.getInt("schedule_id"));
                    item.setTaskId(rs.getInt("task_id"));
                    item.setSlotOrder(rs.getInt("slot_order"));
                    Time start = rs.getTime("planned_start");
                    Time end = rs.getTime("planned_end");
                    item.setPlannedStart(start != null ? start.toLocalTime() : null);
                    item.setPlannedEnd(end != null ? end.toLocalTime() : null);
                    item.setOptimizationScore(rs.getDouble("optimization_score"));
                    item.setOverflow(rs.getInt("is_overflow") == 1);
                    item.setStatusNote(rs.getString("status_note"));
                    item.setTaskTitle(rs.getString("title"));
                    item.setCategory(rs.getString("category"));
                    item.setPriority(Priority.fromString(rs.getString("priority")));
                    Timestamp dl = rs.getTimestamp("deadline");
                    if (dl != null) {
                        item.setDeadline(dl.toLocalDateTime());
                    }
                    item.setEstimatedMinutes(rs.getInt("estimated_minutes"));
                    item.setTaskStatus(TaskStatus.fromString(rs.getString("status")));
                    items.add(item);
                }
            }
        }
        return items;
    }
}
