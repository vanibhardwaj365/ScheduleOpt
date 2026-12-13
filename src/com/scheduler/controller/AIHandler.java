package com.scheduler.controller;

import com.scheduler.config.DBConnection;
import com.scheduler.dao.TaskDao;
import com.scheduler.model.Task;
import com.scheduler.util.JsonUtil;
import com.sun.net.httpserver.HttpExchange;

import java.io.IOException;
import java.sql.SQLException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Backend Controller for NVIDIA Cloud AI (NIM)
 * Supports:
 * 1. POST /api/ai/advisor    - Analyzes user's schedule and gives actionable advice
 * 2. POST /api/ai/parse-task - Converts natural language text into a structured Task
 */
public class AIHandler extends BaseHandler {
    private final TaskDao taskDao = new TaskDao();
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();
    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @Override
    protected void process(HttpExchange exchange) throws IOException, SQLException {
        int userId = requireUser(exchange);
        if (userId <= 0) return;

            String path = exchange.getRequestURI().getPath();
            if (path.endsWith("/parse-task")) {
                handleParseTask(exchange, userId);
            } else {
                handleAdvisor(exchange, userId);
            }
    }

    private void handleAdvisor(HttpExchange exchange, int userId) throws IOException {
        try {
            List<Task> pendingTasks = taskDao.getPendingTasksByUser(userId);
            if (pendingTasks.isEmpty()) {
                String emptyAdvice = "You currently have no pending tasks! Click 'Add New Task' or use AI Quick Add to schedule your activities.";
                sendResponse(exchange, 200, String.format("{\"success\":true,\"advice\":\"%s\",\"model\":\"local\"}", JsonUtil.escape(emptyAdvice)));
                return;
            }

            String taskPrompt = buildTaskSummaryPrompt(pendingTasks);
            String[] result = callNvidiaAdvisor(taskPrompt);

            String jsonResp = String.format("{\"success\":true,\"advice\":\"%s\",\"model\":\"%s\"}",
                    JsonUtil.escape(result[0]),
                    JsonUtil.escape(result[1]));

            sendResponse(exchange, 200, jsonResp);
        } catch (Exception e) {
            e.printStackTrace();
            String fallback = generateFallbackAdvice();
            String jsonResp = String.format("{\"success\":true,\"advice\":\"%s\",\"model\":\"rule-based-advisor\"}", JsonUtil.escape(fallback));
            sendResponse(exchange, 200, jsonResp);
        }
    }

    private void handleParseTask(HttpExchange exchange, int userId) throws IOException {
        String body = JsonUtil.readRequestBody(exchange.getRequestBody());
        Map<String, String> payload = JsonUtil.parseJsonMap(body);
        String rawText = payload.get("text");

        if (rawText == null || rawText.trim().isEmpty()) {
            sendResponse(exchange, 400, JsonUtil.errorResponse("Please enter a task description to parse."));
            return;
        }

        Task parsedTask = null;
        String source = "nvidia-ai";

        String aiJson = callNvidiaTaskParser(rawText.trim());
        if (aiJson != null) {
            parsedTask = buildTaskFromJson(aiJson, userId, rawText.trim());
        }

        if (parsedTask == null) {
            parsedTask = parseTaskLocally(rawText.trim(), userId);
            source = "smart-local-nlp";
        }

        try {
            boolean created = taskDao.createTask(parsedTask);
            if (created) {
                String resp = String.format(
                    "{\"success\":true,\"message\":\"Task created via %s\",\"source\":\"%s\",\"data\":%s}",
                    source, source, parsedTask.toJson()
                );
                sendResponse(exchange, 201, resp);
            } else {
                sendResponse(exchange, 500, JsonUtil.errorResponse("Failed to save parsed task."));
            }
        } catch (Exception e) {
            sendResponse(exchange, 500, JsonUtil.errorResponse("Database error saving parsed task: " + e.getMessage()));
        }
    }

    private String buildTaskSummaryPrompt(List<Task> tasks) {
        StringBuilder sb = new StringBuilder();
        sb.append("Current time is ").append(LocalDateTime.now().toLocalTime().withNano(0)).append(". ");
        sb.append("Here is the list of pending tasks for today: ");

        for (int i = 0; i < tasks.size(); i++) {
            Task t = tasks.get(i);
            sb.append(i + 1).append(") ")
              .append(t.getTitle().replace("\"", "'"))
              .append(" [Priority: ").append(t.getPriority())
              .append(", Category: ").append(t.getCategory())
              .append(", Duration: ").append(t.getEstimatedMinutes()).append(" mins");
            if (t.getDeadline() != null) {
                sb.append(", Deadline: ").append(t.getDeadline().toString());
            }
            sb.append("]. ");
        }
        return sb.toString();
    }

    private String[] callNvidiaAdvisor(String taskPrompt) {
        String apiUrl = DBConnection.getProperty("ai.api.url", "https://integrate.api.nvidia.com/v1/chat/completions");
        String apiKey = DBConnection.getProperty("ai.api.key", "");
        String model = DBConnection.getProperty("ai.model", "meta/llama-3.1-8b-instruct");

        if (apiKey.trim().isEmpty() || apiKey.contains("your-key-here")) {
            return new String[]{generateFallbackAdvice(), "rule-based-advisor"};
        }

        String systemPrompt = "You are an intelligent daily schedule advisor. "
                + "Analyze the user's tasks, deadlines, and priorities. "
                + "Provide 3 to 4 concise, crisp bullet points on the best execution strategy, order of tasks, and rest breaks. "
                + "Keep your tone motivating and professional.";

        String content = invokeNvidiaChat(apiUrl, apiKey, model, systemPrompt, taskPrompt, 0.5, 350);
        if (content != null) {
            return new String[]{content, model.trim()};
        }
        return new String[]{generateFallbackAdvice(), "rule-based-advisor"};
    }

    private String callNvidiaTaskParser(String userText) {
        String apiUrl = DBConnection.getProperty("ai.api.url", "https://integrate.api.nvidia.com/v1/chat/completions");
        String apiKey = DBConnection.getProperty("ai.api.key", "");
        String model = DBConnection.getProperty("ai.model", "meta/llama-3.1-8b-instruct");

        if (apiKey.trim().isEmpty() || apiKey.contains("your-key-here")) {
            return null;
        }

        LocalDateTime now = LocalDateTime.now();
        String systemPrompt = "Extract task details from user text and reply ONLY with a valid single-line JSON object. "
                + "Current datetime is " + now.format(FORMATTER) + ". "
                + "JSON keys required: title (string, concise), description (string), "
                + "priority (HIGH, MEDIUM, or LOW), category (STUDY, WORK, CODING, HEALTH, PERSONAL, or GENERAL), "
                + "estimatedMinutes (integer between 10 and 360), deadline (format yyyy-MM-dd HH:mm:ss). "
                + "Do not include markdown code fences or extra explanation.";

        return invokeNvidiaChat(apiUrl, apiKey, model, systemPrompt, userText, 0.2, 220);
    }

    private String invokeNvidiaChat(String apiUrl, String apiKey, String model, String systemPrompt,
                                    String userPrompt, double temperature, int maxTokens) {
        String requestBody = "{"
                + "\"model\": \"" + model.trim() + "\","
                + "\"messages\": ["
                + "  {\"role\": \"system\", \"content\": \"" + JsonUtil.escape(systemPrompt) + "\"},"
                + "  {\"role\": \"user\", \"content\": \"" + JsonUtil.escape(userPrompt) + "\"}"
                + "],"
                + "\"temperature\": " + temperature + ","
                + "\"max_tokens\": " + maxTokens
                + "}";

        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(apiUrl))
                    .header("Content-Type", "application/json")
                    .header("Authorization", "Bearer " + apiKey.trim())
                    .header("Accept", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(requestBody, StandardCharsets.UTF_8))
                    .timeout(Duration.ofSeconds(12))
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() == 200) {
                return extractContentFromNvidiaResponse(response.body());
            } else {
                System.err.println("[NVIDIA API Error] Status: " + response.statusCode() + " Body: " + response.body());
            }
        } catch (Exception e) {
            System.err.println("[NVIDIA API Connection Note] " + e.getMessage());
        }
        return null;
    }

    private String extractContentFromNvidiaResponse(String responseJson) {
        try {
            Pattern pattern = Pattern.compile("\"content\"\\s*:\\s*\"(.*?)(?<!\\\\)\"", Pattern.DOTALL);
            Matcher matcher = pattern.matcher(responseJson);
            if (matcher.find()) {
                String content = matcher.group(1);
                return content.replace("\\n", "\n")
                              .replace("\\\"", "\"")
                              .replace("\\\\", "\\")
                              .trim();
            }
        } catch (Exception ignored) {}
        return null;
    }

    private Task buildTaskFromJson(String aiResponse, int userId, String fallbackTitle) {
        try {
            int start = aiResponse.indexOf('{');
            int end = aiResponse.lastIndexOf('}');
            if (start < 0 || end <= start) return null;

            String jsonBlock = aiResponse.substring(start, end + 1);
            Map<String, String> parsed = JsonUtil.parseJsonMap(jsonBlock);

            String title = parsed.get("title");
            if (title == null || title.trim().isEmpty()) {
                title = fallbackTitle;
            }

            String desc = parsed.getOrDefault("description", "Created via NVIDIA AI Quick Add");
            String priority = normalizePriority(parsed.get("priority"));
            String category = normalizeCategory(parsed.get("category"));

            int estMinutes = 45;
            if (parsed.containsKey("estimatedMinutes")) {
                try {
                    estMinutes = Math.max(5, Math.min(720, Integer.parseInt(parsed.get("estimatedMinutes").trim())));
                } catch (NumberFormatException ignored) {}
            }

            LocalDateTime deadline = LocalDateTime.now().plusHours(4).withSecond(0).withNano(0);
            String dlStr = parsed.get("deadline");
            if (dlStr != null && !dlStr.trim().isEmpty()) {
                try {
                    String cleanDl = dlStr.replace("T", " ").trim();
                    if (cleanDl.length() == 16) cleanDl += ":00";
                    deadline = LocalDateTime.parse(cleanDl, FORMATTER);
                } catch (Exception ignored) {}
            }

            Task t = new Task();
            t.setUserId(userId);
            t.setTitle(title.trim());
            t.setDescription(desc.trim());
            t.setPriority(priority);
            t.setCategory(category);
            t.setEstimatedMinutes(estMinutes);
            t.setDeadline(deadline);
            t.setStatus("PENDING");
            return t;
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * Deterministic smart local NLP fallback parser (works 100% offline)
     */
    private Task parseTaskLocally(String rawText, int userId) {
        String lower = rawText.toLowerCase(Locale.ROOT);

        // 1. Priority
        String priority = "MEDIUM";
        if (lower.contains("high") || lower.contains("urgent") || lower.contains("asap") || lower.contains("critical")) {
            priority = "HIGH";
        } else if (lower.contains("low") || lower.contains("whenever") || lower.contains("optional")) {
            priority = "LOW";
        }

        // 2. Category
        String category = "GENERAL";
        if (lower.contains("study") || lower.contains("exam") || lower.contains("notes") || lower.contains("dbms") || lower.contains("viva") || lower.contains("read") || lower.contains("ppt")) {
            category = "STUDY";
        } else if (lower.contains("code") || lower.contains("java") || lower.contains("python") || lower.contains("debug") || lower.contains("api") || lower.contains("algorithm") || lower.contains("git")) {
            category = "CODING";
        } else if (lower.contains("gym") || lower.contains("workout") || lower.contains("walk") || lower.contains("run") || lower.contains("yoga") || lower.contains("health")) {
            category = "HEALTH";
        } else if (lower.contains("work") || lower.contains("meeting") || lower.contains("report") || lower.contains("client") || lower.contains("email")) {
            category = "WORK";
        } else if (lower.contains("buy") || lower.contains("home") || lower.contains("personal") || lower.contains("call")) {
            category = "PERSONAL";
        }

        // 3. Duration
        int minutes = 45;
        Matcher minMatch = Pattern.compile("(\\d+)\\s*(min|mins|minute|minutes|m)\\b").matcher(lower);
        Matcher hrMatch = Pattern.compile("(\\d+(?:\\.\\d+)?)\\s*(hr|hrs|hour|hours|h)\\b").matcher(lower);
        if (minMatch.find()) {
            minutes = Math.max(5, Math.min(720, Integer.parseInt(minMatch.group(1))));
        } else if (hrMatch.find()) {
            double hrs = Double.parseDouble(hrMatch.group(1));
            minutes = Math.max(10, Math.min(720, (int) Math.round(hrs * 60)));
        }

        // 4. Deadline
        LocalDateTime now = LocalDateTime.now().withSecond(0).withNano(0);
        LocalDateTime deadline = now.plusHours(4);
        boolean isTomorrow = lower.contains("tomorrow");

        Matcher inHrsMatch = Pattern.compile("in\\s+(\\d+)\\s*(hr|hrs|hour|hours)\\b").matcher(lower);
        Matcher timeMatch = Pattern.compile("(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm)\\b").matcher(lower);
        Matcher time24Match = Pattern.compile("\\b([01]?\\d|2[0-3]):([0-5]\\d)\\b").matcher(lower);

        if (inHrsMatch.find()) {
            deadline = now.plusHours(Integer.parseInt(inHrsMatch.group(1)));
        } else if (timeMatch.find()) {
            int hour = Integer.parseInt(timeMatch.group(1));
            int min = timeMatch.group(2) != null ? Integer.parseInt(timeMatch.group(2)) : 0;
            String ampm = timeMatch.group(3);
            if ("pm".equals(ampm) && hour < 12) hour += 12;
            if ("am".equals(ampm) && hour == 12) hour = 0;

            LocalDate targetDate = isTomorrow ? LocalDate.now().plusDays(1) : LocalDate.now();
            LocalDateTime candidate = LocalDateTime.of(targetDate, LocalTime.of(hour, min));
            if (!isTomorrow && candidate.isBefore(now)) {
                candidate = candidate.plusDays(1);
            }
            deadline = candidate;
        } else if (time24Match.find()) {
            int hour = Integer.parseInt(time24Match.group(1));
            int min = Integer.parseInt(time24Match.group(2));
            LocalDate targetDate = isTomorrow ? LocalDate.now().plusDays(1) : LocalDate.now();
            LocalDateTime candidate = LocalDateTime.of(targetDate, LocalTime.of(hour, min));
            if (!isTomorrow && candidate.isBefore(now)) {
                candidate = candidate.plusDays(1);
            }
            deadline = candidate;
        } else if (isTomorrow) {
            deadline = LocalDateTime.of(LocalDate.now().plusDays(1), LocalTime.of(18, 0));
        }

        // 5. Clean Title
        String cleanTitle = rawText
                .replaceAll("(?i)\\b(high|medium|low)\\s*priority\\b", "")
                .replaceAll("(?i)\\b(urgent|asap)\\b", "")
                .replaceAll("(?i)\\b(for\\s+)?\\d+(?:\\.\\d+)?\\s*(min|mins|minute|minutes|hr|hrs|hour|hours)\\b", "")
                .replaceAll("(?i)\\b(before|by|at|till|until)\\s+\\d{1,2}(?::\\d{2})?\\s*(am|pm)?\\b", "")
                .replaceAll("(?i)\\btomorrow\\b", "")
                .replaceAll("\\s{2,}", " ")
                .trim();

        if (cleanTitle.length() < 3) {
            cleanTitle = rawText;
        }
        cleanTitle = Character.toUpperCase(cleanTitle.charAt(0)) + cleanTitle.substring(1);

        Task t = new Task();
        t.setUserId(userId);
        t.setTitle(cleanTitle);
        t.setDescription("Parsed automatically from: \"" + rawText + "\"");
        t.setPriority(priority);
        t.setCategory(category);
        t.setEstimatedMinutes(minutes);
        t.setDeadline(deadline);
        t.setStatus("PENDING");
        return t;
    }

    private String normalizePriority(String p) {
        if (p == null) return "MEDIUM";
        String up = p.trim().toUpperCase(Locale.ROOT);
        if (up.equals("HIGH") || up.equals("MEDIUM") || up.equals("LOW")) return up;
        return "MEDIUM";
    }

    private String normalizeCategory(String c) {
        if (c == null) return "GENERAL";
        String up = c.trim().toUpperCase(Locale.ROOT);
        if (up.equals("STUDY") || up.equals("WORK") || up.equals("CODING") || up.equals("HEALTH") || up.equals("PERSONAL") || up.equals("GENERAL")) {
            return up;
        }
        return "GENERAL";
    }

    private String generateFallbackAdvice() {
        return "1. Tackle your **High Priority** tasks first while your focus and cognitive energy are at peak levels.\n"
             + "2. Group smaller tasks together into a 30-minute sprint to build quick momentum.\n"
             + "3. Take a 10-minute rest buffer between complex tasks to prevent burnout.\n"
             + "4. Pay special attention to tasks due in the next 3 hours to ensure timely delivery.";
    }

}
