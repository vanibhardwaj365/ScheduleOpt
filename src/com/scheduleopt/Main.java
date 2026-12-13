package com.scheduleopt;

import com.scheduleopt.config.AppConfig;
import com.scheduleopt.dao.ScheduleDAO;
import com.scheduleopt.dao.TaskDAO;
import com.scheduleopt.dao.UserDAO;
import com.scheduleopt.db.DatabaseManager;
import com.scheduleopt.service.AuthService;
import com.scheduleopt.service.DemoSeeder;
import com.scheduleopt.service.ScheduleOptimizerService;
import com.scheduleopt.service.TaskService;
import com.scheduleopt.web.ScheduleOptServer;
import java.nio.file.Paths;
import java.sql.SQLException;

/**
 * Application entry point for Intelligent Daily Schedule Optimizer.
 */
public class Main {
    public static void main(String[] args) {
        AppConfig config = new AppConfig();
        DatabaseManager dbManager = new DatabaseManager(config);

        try {
            dbManager.initializeSchemaIfEnabled();
            System.out.println("Connected to MySQL and verified schema successfully.");
        } catch (SQLException e) {
            System.err.println("Warning: MySQL initialization failed: " + e.getMessage());
            System.err.println("Please verify MySQL is running and db.properties has the right credentials.");
        }

        UserDAO userDAO = new UserDAO(dbManager);
        TaskDAO taskDAO = new TaskDAO(dbManager);
        ScheduleDAO scheduleDAO = new ScheduleDAO(dbManager);

        AuthService authService = new AuthService(userDAO);
        TaskService taskService = new TaskService(taskDAO);
        ScheduleOptimizerService optimizerService = new ScheduleOptimizerService(taskDAO, scheduleDAO);

        DemoSeeder.seedIfEmpty(userDAO, authService, taskService);

        ScheduleOptServer server = new ScheduleOptServer(
                config.getServerPort(),
                Paths.get("web"),
                dbManager,
                authService,
                taskService,
                optimizerService);

        try {
            server.start();
        } catch (Exception e) {
            System.err.println("Failed to start server on port " + config.getServerPort() + ": " + e.getMessage());
            System.exit(1);
        }
    }
}
