package com.scheduler.controller;

import com.scheduler.dao.TaskDao;
import com.scheduler.model.Task;
import com.scheduler.service.ReportService;
import com.scheduler.util.JsonUtil;
import com.sun.net.httpserver.HttpExchange;

import java.io.IOException;
import java.nio.file.Path;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/** GET /api/reports (JSON) and GET /api/reports/export (CSV). */
public class ReportHandler extends BaseHandler {
    private final TaskDao taskDao = new TaskDao();
    private final ReportService reports = new ReportService();

    @Override
    protected void process(HttpExchange exchange) throws IOException, SQLException {
        int userId = requireUser(exchange);
        if (userId <= 0) return;
        if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendResponse(exchange, 405, JsonUtil.errorResponse("Method Not Allowed"));
            return;
        }

        if (exchange.getRequestURI().getPath().endsWith("/export")) {
            List<Task> tasks = taskDao.getAllTasksByUser(userId);
            reports.export(tasks, Path.of("exports", "tasks-user-" + userId + ".csv"));
            exchange.getResponseHeaders().set("Content-Type", "text/csv; charset=UTF-8");
            exchange.getResponseHeaders().set("Content-Disposition", "attachment; filename=\"tasks.csv\"");
            sendResponse(exchange, 200, reports.toCsv(tasks));
            return;
        }

        // Concurrency: the two independent queries run in parallel
        CompletableFuture<List<Task>> tasks = CompletableFuture.supplyAsync(() -> {
            try {
                return taskDao.getAllTasksByUser(userId);
            } catch (SQLException e) {
                throw new IllegalStateException(e);
            }
        });
        String summary = taskDao.getScheduleSummary(userId).toJson();
        String report = reports.toJson(tasks.join(), LocalDateTime.now());
        sendResponse(exchange, 200, JsonUtil.successResponse("Report generated",
                "{\"summary\":" + summary + ",\"details\":" + report + "}"));
    }
}
