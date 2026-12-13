package com.scheduleopt.service;

import com.scheduleopt.config.AppConfig;
import com.scheduleopt.dao.TaskDAO;
import com.scheduleopt.dao.UserDAO;
import com.scheduleopt.db.DatabaseManager;
import com.scheduleopt.model.Priority;
import com.scheduleopt.model.User;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * Seeds a demo user and starter tasks when the users table is empty.
 */
public final class DemoSeeder {
    private DemoSeeder() {}

    public static void seedIfEmpty(UserDAO userDAO, AuthService authService, TaskService taskService) {
        try {
            if (userDAO.countUsers() > 0) {
                return;
            }
            User demo = authService.register("Demo User", "demo", "demo@scheduleopt.local", "demo123");
            LocalDate today = LocalDate.now();

            taskService.createTask(
                    demo.getId(),
                    "Finalize Java JDBC Project Documentation",
                    "Review database schema, screenshots, and working flow notes.",
                    "Study",
                    Priority.HIGH,
                    LocalDateTime.of(today, LocalTime.of(14, 0)),
                    60);

            taskService.createTask(
                    demo.getId(),
                    "Practice Data Structures & Algorithms",
                    "Solve 3 priority-queue and scheduling problems.",
                    "Coding",
                    Priority.HIGH,
                    LocalDateTime.of(today, LocalTime.of(17, 30)),
                    90);

            taskService.createTask(
                    demo.getId(),
                    "Team Standup & Code Review",
                    "Sync on pending pull requests and task assignments.",
                    "Work",
                    Priority.MEDIUM,
                    LocalDateTime.of(today, LocalTime.of(19, 0)),
                    30);

            taskService.createTask(
                    demo.getId(),
                    "Organize Weekly Reading Notes",
                    "Archive completed notes and plan tomorrow's study list.",
                    "Personal",
                    Priority.LOW,
                    LocalDateTime.of(today.plusDays(1), LocalTime.of(20, 0)),
                    45);

            System.out.println("Seeded demo user (demo / demo123) with sample tasks.");
        } catch (SQLException | IllegalArgumentException e) {
            System.err.println("Demo seed skipped: " + e.getMessage());
        }
    }

    public static void main(String[] args) throws SQLException {
        AppConfig config = new AppConfig();
        DatabaseManager dbManager = new DatabaseManager(config);
        dbManager.initializeSchemaIfEnabled();
        UserDAO userDAO = new UserDAO(dbManager);
        TaskDAO taskDAO = new TaskDAO(dbManager);
        seedIfEmpty(userDAO, new AuthService(userDAO), new TaskService(taskDAO));
    }
}
