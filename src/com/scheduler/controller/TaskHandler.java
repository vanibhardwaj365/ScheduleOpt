package com.scheduler.controller;

import com.scheduler.dao.TaskDao;
import com.scheduler.model.Task;
import com.scheduler.exception.ValidationException;
import com.scheduler.util.JsonUtil;
import com.scheduler.util.TaskValidator;
import com.sun.net.httpserver.HttpExchange;

import java.io.IOException;
import java.sql.SQLException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Map;

public class TaskHandler extends BaseHandler {
    private final TaskDao taskDao = new TaskDao();
    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @Override
    protected void process(HttpExchange exchange) throws IOException, SQLException {
        int userId = requireUser(exchange);
        if (userId <= 0) return;

        String method = exchange.getRequestMethod();
        String path = exchange.getRequestURI().getPath();

            if ("GET".equalsIgnoreCase(method)) {
                handleGetTasks(exchange, userId);
            } else if ("POST".equalsIgnoreCase(method)) {
                if (path.contains("/toggle")) {
                    handleToggleTask(exchange, userId, path);
                } else if (path.endsWith("/reset-demo")) {
                    handleResetDemo(exchange, userId);
                } else {
                    handleCreateTask(exchange, userId);
                }
            } else if ("PUT".equalsIgnoreCase(method)) {
                handleUpdateTask(exchange, userId, path);
            } else if ("DELETE".equalsIgnoreCase(method)) {
                handleDeleteTask(exchange, userId, path);
            } else {
                sendResponse(exchange, 405, JsonUtil.errorResponse("Method Not Allowed"));
            }
    }

    private void handleGetTasks(HttpExchange exchange, int userId) throws IOException {
        try {
            List<Task> tasks = taskDao.getAllTasksByUser(userId);
            StringBuilder sb = new StringBuilder("[");
            for (int i = 0; i < tasks.size(); i++) {
                sb.append(tasks.get(i).toJson());
                if (i < tasks.size() - 1) sb.append(",");
            }
            sb.append("]");
            sendResponse(exchange, 200, JsonUtil.successResponse("Tasks retrieved", sb.toString()));
        } catch (Exception e) {
            sendResponse(exchange, 500, JsonUtil.errorResponse("Database error: " + e.getMessage()));
        }
    }

    private void handleCreateTask(HttpExchange exchange, int userId) throws IOException, SQLException {
        String body = JsonUtil.readRequestBody(exchange.getRequestBody());
        Map<String, String> data = JsonUtil.parseJsonMap(body);

        String title = data.get("title");
        String description = data.get("description");
        String priority = data.get("priority");
        String category = data.get("category");
        String deadlineStr = data.get("deadline");
        String estMinStr = data.get("estimatedMinutes");

        if (title == null || title.trim().isEmpty() || deadlineStr == null || deadlineStr.trim().isEmpty()) {
            sendResponse(exchange, 400, JsonUtil.errorResponse("Task title and deadline are required."));
            return;
        }

        try {
            LocalDateTime deadline = parseDateTime(deadlineStr);
            int estimatedMinutes = 30;
            if (estMinStr != null && !estMinStr.trim().isEmpty()) {
                estimatedMinutes = TaskValidator.parseInt(estMinStr, "Estimated minutes");
            }

            Task task = new Task();
            task.setUserId(userId);
            task.setTitle(title.trim());
            task.setDescription(description != null ? description.trim() : "");
            task.setPriority(priority != null ? priority.toUpperCase().trim() : "MEDIUM");
            task.setCategory(category != null ? category.toUpperCase().trim() : "GENERAL");
            task.setDeadline(deadline);
            task.setEstimatedMinutes(estimatedMinutes);
            task.setStatus("PENDING");

            TaskValidator.validate(task);
            boolean created = taskDao.createTask(task);
            if (created) {
                sendResponse(exchange, 201, JsonUtil.successResponse("Task created successfully", task.toJson()));
            } else {
                sendResponse(exchange, 500, JsonUtil.errorResponse("Failed to create task"));
            }
        } catch (DateTimeParseException e) {
            throw new ValidationException("Deadline must look like yyyy-MM-dd HH:mm.");
        }
    }

    private void handleUpdateTask(HttpExchange exchange, int userId, String path) throws IOException, SQLException {
        String body = JsonUtil.readRequestBody(exchange.getRequestBody());
        Map<String, String> data = JsonUtil.parseJsonMap(body);

        int taskId = extractIdFromPath(path, exchange);
        if (taskId <= 0 && data.containsKey("id")) {
            try { taskId = Integer.parseInt(data.get("id")); } catch (NumberFormatException ignored) {}
        }

        if (taskId <= 0) {
            sendResponse(exchange, 400, JsonUtil.errorResponse("Valid Task ID is required"));
            return;
        }

        try {
            Task task = taskDao.getTaskById(taskId, userId);
            if (task == null) {
                sendResponse(exchange, 404, JsonUtil.errorResponse("Task not found"));
                return;
            }

            if (data.containsKey("title") && !data.get("title").trim().isEmpty()) {
                task.setTitle(data.get("title").trim());
            }
            if (data.containsKey("description")) {
                task.setDescription(data.get("description").trim());
            }
            if (data.containsKey("priority")) {
                task.setPriority(data.get("priority").toUpperCase().trim());
            }
            if (data.containsKey("category")) {
                task.setCategory(data.get("category").toUpperCase().trim());
            }
            if (data.containsKey("deadline") && !data.get("deadline").trim().isEmpty()) {
                task.setDeadline(parseDateTime(data.get("deadline")));
            }
            if (data.containsKey("estimatedMinutes")) {
                task.setEstimatedMinutes(TaskValidator.parseInt(data.get("estimatedMinutes"), "Estimated minutes"));
            }
            if (data.containsKey("status")) {
                task.setStatus(data.get("status").toUpperCase().trim());
            }

            TaskValidator.validate(task);
            boolean updated = taskDao.updateTask(task);
            if (updated) {
                sendResponse(exchange, 200, JsonUtil.successResponse("Task updated successfully", task.toJson()));
            } else {
                sendResponse(exchange, 500, JsonUtil.errorResponse("Failed to update task"));
            }
        } catch (DateTimeParseException e) {
            throw new ValidationException("Deadline must look like yyyy-MM-dd HH:mm.");
        }
    }

    private void handleDeleteTask(HttpExchange exchange, int userId, String path) throws IOException {
        int taskId = extractIdFromPath(path, exchange);
        if (taskId <= 0) {
            sendResponse(exchange, 400, JsonUtil.errorResponse("Valid Task ID is required"));
            return;
        }

        try {
            boolean deleted = taskDao.deleteTask(taskId, userId);
            if (deleted) {
                sendResponse(exchange, 200, JsonUtil.successResponse("Task deleted successfully", "{\"id\":" + taskId + "}"));
            } else {
                sendResponse(exchange, 404, JsonUtil.errorResponse("Task not found or not owned by user"));
            }
        } catch (Exception e) {
            sendResponse(exchange, 500, JsonUtil.errorResponse("Error deleting task: " + e.getMessage()));
        }
    }

    private void handleToggleTask(HttpExchange exchange, int userId, String path) throws IOException {
        int taskId = extractIdFromPath(path, exchange);
        if (taskId <= 0) {
            sendResponse(exchange, 400, JsonUtil.errorResponse("Valid Task ID is required"));
            return;
        }

        try {
            boolean toggled = taskDao.toggleTaskStatus(taskId, userId);
            if (toggled) {
                Task updated = taskDao.getTaskById(taskId, userId);
                sendResponse(exchange, 200, JsonUtil.successResponse("Task status toggled", updated != null ? updated.toJson() : "null"));
            } else {
                sendResponse(exchange, 404, JsonUtil.errorResponse("Task not found"));
            }
        } catch (Exception e) {
            sendResponse(exchange, 500, JsonUtil.errorResponse("Error toggling task: " + e.getMessage()));
        }
    }

    private void handleResetDemo(HttpExchange exchange, int userId) throws IOException {
        try {
            taskDao.resetDemoTasks(userId);
            sendResponse(exchange, 200, JsonUtil.successResponse("Demo tasks reloaded successfully!", "null"));
        } catch (Exception e) {
            sendResponse(exchange, 500, JsonUtil.errorResponse("Error resetting demo tasks: " + e.getMessage()));
        }
    }

    private int extractIdFromPath(String path, HttpExchange exchange) {
        // Example: /api/tasks/12 or /api/tasks/12/toggle
        String[] parts = path.split("/");
        for (int i = 0; i < parts.length; i++) {
            if ("tasks".equalsIgnoreCase(parts[i]) && i + 1 < parts.length) {
                try {
                    return Integer.parseInt(parts[i + 1]);
                } catch (NumberFormatException ignored) {}
            }
        }
        // Try query param 'id'
        String query = exchange.getRequestURI().getQuery();
        if (query != null) {
            for (String param : query.split("&")) {
                String[] pair = param.split("=");
                if (pair.length == 2 && "id".equalsIgnoreCase(pair[0])) {
                    try { return Integer.parseInt(pair[1]); } catch (NumberFormatException ignored) {}
                }
            }
        }
        return -1;
    }

    private LocalDateTime parseDateTime(String raw) {
        raw = raw.replace("T", " ").trim();
        if (raw.length() == 16) {
            raw += ":00";
        }
        return LocalDateTime.parse(raw, FORMATTER);
    }

}
