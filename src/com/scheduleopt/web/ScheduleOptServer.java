package com.scheduleopt.web;

import com.scheduleopt.db.DatabaseManager;
import com.scheduleopt.model.DailySummary;
import com.scheduleopt.model.Priority;
import com.scheduleopt.model.Schedule;
import com.scheduleopt.model.Task;
import com.scheduleopt.model.TaskStatus;
import com.scheduleopt.model.User;
import com.scheduleopt.service.AuthService;
import com.scheduleopt.service.ScheduleOptimizerService;
import com.scheduleopt.service.TaskService;
import com.scheduleopt.util.JsonUtil;
import com.scheduleopt.util.ValidationUtil;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;

/**
 * Embedded Java HTTP server serving the HTML/CSS frontend and REST API endpoints.
 */
public class ScheduleOptServer {
    private final int port;
    private final Path webRoot;
    private final DatabaseManager dbManager;
    private final AuthService authService;
    private final TaskService taskService;
    private final ScheduleOptimizerService optimizerService;
    private final SessionManager sessionManager = new SessionManager();
    private HttpServer server;

    public ScheduleOptServer(int port, Path webRoot, DatabaseManager dbManager,
                             AuthService authService, TaskService taskService,
                             ScheduleOptimizerService optimizerService) {
        this.port = port;
        this.webRoot = webRoot.toAbsolutePath().normalize();
        this.dbManager = dbManager;
        this.authService = authService;
        this.taskService = taskService;
        this.optimizerService = optimizerService;
    }

    public void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress(port), 0);
        server.setExecutor(Executors.newFixedThreadPool(8));

        server.createContext("/api/health", this::handleHealth);
        server.createContext("/api/auth/register", this::handleRegister);
        server.createContext("/api/auth/login", this::handleLogin);
        server.createContext("/api/auth/logout", this::handleLogout);
        server.createContext("/api/auth/me", this::handleMe);
        server.createContext("/api/user/work-hours", this::handleWorkHours);
        server.createContext("/api/tasks", this::handleTasks);
        server.createContext("/api/schedule", this::handleSchedule);
        server.createContext("/", this::handleStatic);

        server.start();
        System.out.println("Intelligent Daily Schedule Optimizer running at http://localhost:" + port);
    }

    public void stop() {
        if (server != null) {
            server.stop(0);
        }
    }

    private void handleHealth(HttpExchange exchange) throws IOException {
        if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
            HttpHelper.sendJson(exchange, 405, JsonUtil.error("Method not allowed"));
            return;
        }
        boolean dbOk = dbManager.testConnection();
        HttpHelper.sendJson(exchange, 200,
                "{\"success\":true,\"databaseConnected\":" + dbOk + "}");
    }

    private void handleRegister(HttpExchange exchange) throws IOException {
        if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            HttpHelper.sendJson(exchange, 405, JsonUtil.error("Method not allowed"));
            return;
        }
        try {
            Map<String, String> body = JsonUtil.parseObject(HttpHelper.readBody(exchange));
            User user = authService.register(
                    body.get("fullName"),
                    body.get("username"),
                    body.get("email"),
                    body.get("password"));
            String token = sessionManager.createSession(user.getId());
            HttpHelper.setSessionCookie(exchange, token);
            HttpHelper.sendJson(exchange, 201,
                    "{\"success\":true,\"user\":" + JsonUtil.userToJson(user) + "}");
        } catch (IllegalArgumentException e) {
            HttpHelper.sendJson(exchange, 400, JsonUtil.error(e.getMessage()));
        } catch (SQLException e) {
            HttpHelper.sendJson(exchange, 500, JsonUtil.error("Database error: " + e.getMessage()));
        }
    }

    private void handleLogin(HttpExchange exchange) throws IOException {
        if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            HttpHelper.sendJson(exchange, 405, JsonUtil.error("Method not allowed"));
            return;
        }
        try {
            Map<String, String> body = JsonUtil.parseObject(HttpHelper.readBody(exchange));
            User user = authService.login(body.get("identifier"), body.get("password"));
            String token = sessionManager.createSession(user.getId());
            HttpHelper.setSessionCookie(exchange, token);
            HttpHelper.sendJson(exchange, 200,
                    "{\"success\":true,\"user\":" + JsonUtil.userToJson(user) + "}");
        } catch (IllegalArgumentException e) {
            HttpHelper.sendJson(exchange, 401, JsonUtil.error(e.getMessage()));
        } catch (SQLException e) {
            HttpHelper.sendJson(exchange, 500, JsonUtil.error("Database error: " + e.getMessage()));
        }
    }

    private void handleLogout(HttpExchange exchange) throws IOException {
        if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            HttpHelper.sendJson(exchange, 405, JsonUtil.error("Method not allowed"));
            return;
        }
        String token = HttpHelper.getCookie(exchange, HttpHelper.SESSION_COOKIE);
        sessionManager.invalidate(token);
        HttpHelper.clearSessionCookie(exchange);
        HttpHelper.sendJson(exchange, 200, JsonUtil.okMessage("Logged out"));
    }

    private void handleMe(HttpExchange exchange) throws IOException {
        if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
            HttpHelper.sendJson(exchange, 405, JsonUtil.error("Method not allowed"));
            return;
        }
        User user = requireUser(exchange);
        if (user == null) {
            return;
        }
        HttpHelper.sendJson(exchange, 200,
                "{\"success\":true,\"user\":" + JsonUtil.userToJson(user) + "}");
    }

    private void handleWorkHours(HttpExchange exchange) throws IOException {
        if (!"PUT".equalsIgnoreCase(exchange.getRequestMethod())) {
            HttpHelper.sendJson(exchange, 405, JsonUtil.error("Method not allowed"));
            return;
        }
        User user = requireUser(exchange);
        if (user == null) {
            return;
        }
        try {
            Map<String, String> body = JsonUtil.parseObject(HttpHelper.readBody(exchange));
            LocalTime start = ValidationUtil.parseTime(body.get("workStartTime"), null);
            LocalTime end = ValidationUtil.parseTime(body.get("workEndTime"), null);
            authService.updateWorkHours(user.getId(), start, end);
            User updated = authService.getUserById(user.getId());
            HttpHelper.sendJson(exchange, 200,
                    "{\"success\":true,\"user\":" + JsonUtil.userToJson(updated) + "}");
        } catch (IllegalArgumentException e) {
            HttpHelper.sendJson(exchange, 400, JsonUtil.error(e.getMessage()));
        } catch (SQLException e) {
            HttpHelper.sendJson(exchange, 500, JsonUtil.error("Database error: " + e.getMessage()));
        }
    }

    private void handleTasks(HttpExchange exchange) throws IOException {
        User user = requireUser(exchange);
        if (user == null) {
            return;
        }
        String method = exchange.getRequestMethod().toUpperCase();
        String path = exchange.getRequestURI().getPath();

        try {
            if ("/api/tasks".equals(path)) {
                if ("GET".equals(method)) {
                    List<Task> tasks = taskService.getUserTasks(user.getId());
                    DailySummary summary = taskService.getDailySummary(user.getId(), LocalDate.now());
                    HttpHelper.sendJson(exchange, 200,
                            "{\"success\":true,\"tasks\":" + JsonUtil.tasksToJson(tasks)
                            + ",\"summary\":" + JsonUtil.summaryToJson(summary) + "}");
                    return;
                }
                if ("POST".equals(method)) {
                    Map<String, String> body = JsonUtil.parseObject(HttpHelper.readBody(exchange));
                    Task created = taskService.createTask(
                            user.getId(),
                            body.get("title"),
                            body.get("description"),
                            body.get("category"),
                            Priority.fromString(body.get("priority")),
                            ValidationUtil.parseDateTime(body.get("deadline")),
                            parseInt(body.get("estimatedMinutes"), 30));
                    HttpHelper.sendJson(exchange, 201,
                            "{\"success\":true,\"task\":" + JsonUtil.taskToJson(created) + "}");
                    return;
                }
            }

            if (path.startsWith("/api/tasks/")) {
                String remainder = path.substring("/api/tasks/".length());
                if (remainder.endsWith("/status") && "PATCH".equals(method)) {
                    int taskId = Integer.parseInt(remainder.substring(0, remainder.length() - "/status".length()));
                    Map<String, String> body = JsonUtil.parseObject(HttpHelper.readBody(exchange));
                    boolean completed = "COMPLETED".equalsIgnoreCase(body.get("status"))
                            || "true".equalsIgnoreCase(body.get("completed"));
                    Task updated = taskService.toggleTaskCompletion(user.getId(), taskId, completed);
                    HttpHelper.sendJson(exchange, 200,
                            "{\"success\":true,\"task\":" + JsonUtil.taskToJson(updated) + "}");
                    return;
                }

                int taskId = Integer.parseInt(remainder);
                if ("PUT".equals(method)) {
                    Map<String, String> body = JsonUtil.parseObject(HttpHelper.readBody(exchange));
                    Task updated = taskService.updateTask(
                            user.getId(),
                            taskId,
                            body.get("title"),
                            body.get("description"),
                            body.get("category"),
                            Priority.fromString(body.get("priority")),
                            ValidationUtil.parseDateTime(body.get("deadline")),
                            parseInt(body.get("estimatedMinutes"), 30),
                            body.containsKey("status") ? TaskStatus.fromString(body.get("status")) : null);
                    HttpHelper.sendJson(exchange, 200,
                            "{\"success\":true,\"task\":" + JsonUtil.taskToJson(updated) + "}");
                    return;
                }
                if ("DELETE".equals(method)) {
                    boolean deleted = taskService.deleteTask(user.getId(), taskId);
                    if (!deleted) {
                        HttpHelper.sendJson(exchange, 404, JsonUtil.error("Task not found."));
                        return;
                    }
                    HttpHelper.sendJson(exchange, 200, JsonUtil.okMessage("Task deleted."));
                    return;
                }
            }

            HttpHelper.sendJson(exchange, 404, JsonUtil.error("Endpoint not found"));
        } catch (NumberFormatException e) {
            HttpHelper.sendJson(exchange, 400, JsonUtil.error("Invalid task ID or number format."));
        } catch (IllegalArgumentException e) {
            HttpHelper.sendJson(exchange, 400, JsonUtil.error(e.getMessage()));
        } catch (SQLException e) {
            HttpHelper.sendJson(exchange, 500, JsonUtil.error("Database error: " + e.getMessage()));
        }
    }

    private void handleSchedule(HttpExchange exchange) throws IOException {
        User user = requireUser(exchange);
        if (user == null) {
            return;
        }
        String method = exchange.getRequestMethod().toUpperCase();
        String path = exchange.getRequestURI().getPath();

        try {
            if ("/api/schedule".equals(path) && "GET".equals(method)) {
                Map<String, String> query = HttpHelper.parseQuery(exchange.getRequestURI().getRawQuery());
                LocalDate date = ValidationUtil.parseDate(query.get("date"), LocalDate.now());
                Schedule saved = optimizerService.getSavedSchedule(user.getId(), date);
                if (saved == null) {
                    HttpHelper.sendJson(exchange, 200, "{\"success\":true,\"schedule\":null}");
                } else {
                    HttpHelper.sendJson(exchange, 200,
                            "{\"success\":true,\"schedule\":" + JsonUtil.scheduleToJson(saved) + "}");
                }
                return;
            }

            if ("/api/schedule/optimize".equals(path) && "POST".equals(method)) {
                Map<String, String> body = JsonUtil.parseObject(HttpHelper.readBody(exchange));
                LocalDate date = ValidationUtil.parseDate(body.get("date"), LocalDate.now());
                LocalTime workStart = ValidationUtil.parseTime(body.get("workStart"), user.getWorkStartTime());
                LocalTime workEnd = ValidationUtil.parseTime(body.get("workEnd"), user.getWorkEndTime());

                if (workStart != null && workEnd != null && workEnd.isAfter(workStart)) {
                    authService.updateWorkHours(user.getId(), workStart, workEnd);
                }
                Schedule generated = optimizerService.generateAndSaveSchedule(user.getId(), date, workStart, workEnd);
                HttpHelper.sendJson(exchange, 200,
                        "{\"success\":true,\"schedule\":" + JsonUtil.scheduleToJson(generated) + "}");
                return;
            }

            HttpHelper.sendJson(exchange, 404, JsonUtil.error("Endpoint not found"));
        } catch (IllegalArgumentException e) {
            HttpHelper.sendJson(exchange, 400, JsonUtil.error(e.getMessage()));
        } catch (SQLException e) {
            HttpHelper.sendJson(exchange, 500, JsonUtil.error("Database error: " + e.getMessage()));
        }
    }

    private void handleStatic(HttpExchange exchange) throws IOException {
        if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
            HttpHelper.sendJson(exchange, 405, JsonUtil.error("Method not allowed"));
            return;
        }
        String reqPath = exchange.getRequestURI().getPath();
        if ("/".equals(reqPath)) {
            reqPath = "/index.html";
        }
        Path resolved = webRoot.resolve(reqPath.substring(1)).normalize();
        if (!resolved.startsWith(webRoot) || !Files.exists(resolved) || Files.isDirectory(resolved)) {
            byte[] notFound = "<h1>404 - Page Not Found</h1>".getBytes(java.nio.charset.StandardCharsets.UTF_8);
            HttpHelper.sendBytes(exchange, 404, "text/html; charset=UTF-8", notFound);
            return;
        }
        byte[] data = Files.readAllBytes(resolved);
        HttpHelper.sendBytes(exchange, 200, detectContentType(resolved), data);
    }

    private User requireUser(HttpExchange exchange) throws IOException {
        String token = HttpHelper.getCookie(exchange, HttpHelper.SESSION_COOKIE);
        Integer userId = sessionManager.getUserId(token);
        if (userId == null) {
            HttpHelper.sendJson(exchange, 401, JsonUtil.error("Authentication required. Please log in."));
            return null;
        }
        try {
            User user = authService.getUserById(userId);
            if (user == null) {
                HttpHelper.sendJson(exchange, 401, JsonUtil.error("User session expired."));
                return null;
            }
            return user;
        } catch (SQLException e) {
            HttpHelper.sendJson(exchange, 500, JsonUtil.error("Database error: " + e.getMessage()));
            return null;
        }
    }

    private int parseInt(String raw, int fallback) {
        if (ValidationUtil.isBlank(raw)) {
            return fallback;
        }
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private String detectContentType(Path file) {
        String name = file.getFileName().toString().toLowerCase();
        if (name.endsWith(".html")) return "text/html; charset=UTF-8";
        if (name.endsWith(".css")) return "text/css; charset=UTF-8";
        if (name.endsWith(".js")) return "application/javascript; charset=UTF-8";
        if (name.endsWith(".json")) return "application/json; charset=UTF-8";
        if (name.endsWith(".svg")) return "image/svg+xml";
        if (name.endsWith(".png")) return "image/png";
        return "application/octet-stream";
    }
}
