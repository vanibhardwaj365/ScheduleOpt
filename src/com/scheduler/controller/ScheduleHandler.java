package com.scheduler.controller;

import com.scheduler.dao.TaskDao;
import com.scheduler.model.ScheduleSummary;
import com.scheduler.model.Task;
import com.scheduler.service.ScheduleOptimizer;
import com.scheduler.util.JsonUtil;
import com.sun.net.httpserver.HttpExchange;

import java.io.IOException;
import java.sql.SQLException;
import java.nio.charset.StandardCharsets;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;

public class ScheduleHandler extends BaseHandler {
    private final ScheduleOptimizer optimizer = new ScheduleOptimizer();
    private final TaskDao taskDao = new TaskDao();

    @Override
    protected void process(HttpExchange exchange) throws IOException, SQLException {
        int userId = requireUser(exchange);
        if (userId <= 0) return;

        String method = exchange.getRequestMethod();
        String path = exchange.getRequestURI().getPath();

            if ("POST".equalsIgnoreCase(method) && path.endsWith("/optimize")) {
                handleOptimizeSchedule(exchange, userId);
            } else if ("GET".equalsIgnoreCase(method) && path.endsWith("/summary")) {
                handleGetSummary(exchange, userId);
            } else {
                sendResponse(exchange, 404, JsonUtil.errorResponse("Schedule endpoint not found"));
            }
    }

    private void handleOptimizeSchedule(HttpExchange exchange, int userId) throws IOException {
        try {
            String body = JsonUtil.readRequestBody(exchange.getRequestBody());
            Map<String, String> params = JsonUtil.parseJsonMap(body);

            int bufferMinutes = 10;
            if (params.containsKey("bufferMinutes") && !params.get("bufferMinutes").isEmpty()) {
                try {
                    bufferMinutes = Integer.parseInt(params.get("bufferMinutes").trim());
                } catch (NumberFormatException ignored) {}
            }

            LocalTime customStartTime = null;
            String startStr = params.get("startTime");
            if (startStr != null && !startStr.trim().isEmpty() && !"NOW".equalsIgnoreCase(startStr.trim())) {
                try {
                    customStartTime = LocalTime.parse(startStr.trim());
                } catch (Exception ignored) {}
            }

            List<Task> optimized = optimizer.optimizeSchedule(userId, bufferMinutes, customStartTime);
            StringBuilder sb = new StringBuilder("[");
            for (int i = 0; i < optimized.size(); i++) {
                sb.append(optimized.get(i).toJson());
                if (i < optimized.size() - 1) sb.append(",");
            }
            sb.append("]");

            sendResponse(exchange, 200, JsonUtil.successResponse("Schedule intelligently optimized successfully!", sb.toString()));
        } catch (Exception e) {
            sendResponse(exchange, 500, JsonUtil.errorResponse("Optimization error: " + e.getMessage()));
        }
    }

    private void handleGetSummary(HttpExchange exchange, int userId) throws IOException {
        try {
            ScheduleSummary summary = taskDao.getScheduleSummary(userId);
            sendResponse(exchange, 200, JsonUtil.successResponse("Daily summary loaded", summary.toJson()));
        } catch (Exception e) {
            sendResponse(exchange, 500, JsonUtil.errorResponse("Error fetching summary: " + e.getMessage()));
        }
    }

}
