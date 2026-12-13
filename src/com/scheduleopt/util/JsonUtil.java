package com.scheduleopt.util;

import com.scheduleopt.model.DailySummary;
import com.scheduleopt.model.Schedule;
import com.scheduleopt.model.ScheduleItem;
import com.scheduleopt.model.Task;
import com.scheduleopt.model.User;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Lightweight pure-Java JSON serializer and request body parser.
 */
public final class JsonUtil {
    private static final DateTimeFormatter DT_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm");
    private static final DateTimeFormatter T_FMT = DateTimeFormatter.ofPattern("HH:mm");

    private JsonUtil() {}

    public static String escape(String value) {
        if (value == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder(value.length() + 16);
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '\\': sb.append("\\\\"); break;
                case '"':  sb.append("\\\""); break;
                case '\b': sb.append("\\b");  break;
                case '\f': sb.append("\\f");  break;
                case '\n': sb.append("\\n");  break;
                case '\r': sb.append("\\r");  break;
                case '\t': sb.append("\\t");  break;
                default:
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
            }
        }
        return sb.toString();
    }

    public static String str(String value) {
        return value == null ? "null" : "\"" + escape(value) + "\"";
    }

    public static String error(String message) {
        return "{\"success\":false,\"error\":" + str(message) + "}";
    }

    public static String okMessage(String message) {
        return "{\"success\":true,\"message\":" + str(message) + "}";
    }

    public static String userToJson(User user) {
        return "{"
                + "\"id\":" + user.getId() + ","
                + "\"fullName\":" + str(user.getFullName()) + ","
                + "\"username\":" + str(user.getUsername()) + ","
                + "\"email\":" + str(user.getEmail()) + ","
                + "\"workStartTime\":" + str(user.getWorkStartTime() != null ? user.getWorkStartTime().format(T_FMT) : "09:00") + ","
                + "\"workEndTime\":" + str(user.getWorkEndTime() != null ? user.getWorkEndTime().format(T_FMT) : "21:00")
                + "}";
    }

    public static String taskToJson(Task task) {
        return "{"
                + "\"id\":" + task.getId() + ","
                + "\"userId\":" + task.getUserId() + ","
                + "\"title\":" + str(task.getTitle()) + ","
                + "\"description\":" + str(task.getDescription() != null ? task.getDescription() : "") + ","
                + "\"category\":" + str(task.getCategory() != null ? task.getCategory() : "General") + ","
                + "\"priority\":" + str(task.getPriority() != null ? task.getPriority().name() : "MEDIUM") + ","
                + "\"deadline\":" + str(task.getDeadline() != null ? task.getDeadline().format(DT_FMT) : null) + ","
                + "\"estimatedMinutes\":" + task.getEstimatedMinutes() + ","
                + "\"status\":" + str(task.getStatus() != null ? task.getStatus().name() : "PENDING") + ","
                + "\"completedAt\":" + str(task.getCompletedAt() != null ? task.getCompletedAt().format(DT_FMT) : null)
                + "}";
    }

    public static String tasksToJson(List<Task> tasks) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < tasks.size(); i++) {
            if (i > 0) sb.append(",");
            sb.append(taskToJson(tasks.get(i)));
        }
        sb.append("]");
        return sb.toString();
    }

    public static String summaryToJson(DailySummary s) {
        return "{"
                + "\"totalTasks\":" + s.getTotalTasks() + ","
                + "\"completedTasks\":" + s.getCompletedTasks() + ","
                + "\"pendingTasks\":" + s.getPendingTasks() + ","
                + "\"overdueTasks\":" + s.getOverdueTasks() + ","
                + "\"dueTodayTasks\":" + s.getDueTodayTasks() + ","
                + "\"highPriorityPending\":" + s.getHighPriorityPending() + ","
                + "\"totalEstimatedMinutes\":" + s.getTotalEstimatedMinutes() + ","
                + "\"completedMinutes\":" + s.getCompletedMinutes() + ","
                + "\"pendingMinutes\":" + s.getPendingMinutes() + ","
                + "\"completionRate\":" + String.format(java.util.Locale.US, "%.1f", s.getCompletionRate())
                + "}";
    }

    public static String scheduleToJson(Schedule schedule) {
        StringBuilder itemsJson = new StringBuilder("[");
        List<ScheduleItem> items = schedule.getItems();
        for (int i = 0; i < items.size(); i++) {
            if (i > 0) itemsJson.append(",");
            ScheduleItem item = items.get(i);
            itemsJson.append("{")
                    .append("\"id\":").append(item.getId()).append(",")
                    .append("\"taskId\":").append(item.getTaskId()).append(",")
                    .append("\"slotOrder\":").append(item.getSlotOrder()).append(",")
                    .append("\"plannedStart\":").append(str(item.getPlannedStart() != null ? item.getPlannedStart().format(T_FMT) : null)).append(",")
                    .append("\"plannedEnd\":").append(str(item.getPlannedEnd() != null ? item.getPlannedEnd().format(T_FMT) : null)).append(",")
                    .append("\"optimizationScore\":").append(String.format(java.util.Locale.US, "%.2f", item.getOptimizationScore())).append(",")
                    .append("\"overflow\":").append(item.isOverflow()).append(",")
                    .append("\"statusNote\":").append(str(item.getStatusNote())).append(",")
                    .append("\"taskTitle\":").append(str(item.getTaskTitle())).append(",")
                    .append("\"category\":").append(str(item.getCategory())).append(",")
                    .append("\"priority\":").append(str(item.getPriority() != null ? item.getPriority().name() : "MEDIUM")).append(",")
                    .append("\"deadline\":").append(str(item.getDeadline() != null ? item.getDeadline().format(DT_FMT) : null)).append(",")
                    .append("\"estimatedMinutes\":").append(item.getEstimatedMinutes()).append(",")
                    .append("\"taskStatus\":").append(str(item.getTaskStatus() != null ? item.getTaskStatus().name() : "PENDING"))
                    .append("}");
        }
        itemsJson.append("]");

        return "{"
                + "\"id\":" + schedule.getId() + ","
                + "\"scheduleDate\":" + str(schedule.getScheduleDate() != null ? schedule.getScheduleDate().toString() : null) + ","
                + "\"workStart\":" + str(schedule.getWorkStart() != null ? schedule.getWorkStart().format(T_FMT) : "09:00") + ","
                + "\"workEnd\":" + str(schedule.getWorkEnd() != null ? schedule.getWorkEnd().format(T_FMT) : "21:00") + ","
                + "\"totalTasks\":" + schedule.getTotalTasks() + ","
                + "\"scheduledMinutes\":" + schedule.getScheduledMinutes() + ","
                + "\"overflowTasks\":" + schedule.getOverflowTasks() + ","
                + "\"items\":" + itemsJson
                + "}";
    }

    /**
     * Parses a JSON object with primitive string, number, boolean, or null values into a flat map.
     */
    public static Map<String, String> parseObject(String json) {
        Map<String, String> result = new HashMap<>();
        if (json == null) {
            return result;
        }
        String src = json.trim();
        if (src.isEmpty() || src.charAt(0) != '{') {
            return result;
        }

        int i = 1;
        int len = src.length();
        while (i < len) {
            i = skipWhitespaceAndCommas(src, i);
            if (i >= len || src.charAt(i) == '}') {
                break;
            }
            if (src.charAt(i) != '"') {
                break;
            }
            ParsedToken keyToken = readString(src, i);
            i = skipWhitespace(src, keyToken.nextIndex);
            if (i >= len || src.charAt(i) != ':') {
                break;
            }
            i = skipWhitespace(src, i + 1);
            if (i >= len) {
                break;
            }
            char ch = src.charAt(i);
            if (ch == '"') {
                ParsedToken valToken = readString(src, i);
                result.put(keyToken.value, valToken.value);
                i = valToken.nextIndex;
            } else {
                int start = i;
                while (i < len && src.charAt(i) != ',' && src.charAt(i) != '}' && !Character.isWhitespace(src.charAt(i))) {
                    i++;
                }
                String rawVal = src.substring(start, i).trim();
                if (!"null".equals(rawVal)) {
                    result.put(keyToken.value, rawVal);
                }
            }
        }
        return result;
    }

    private static int skipWhitespace(String s, int index) {
        while (index < s.length() && Character.isWhitespace(s.charAt(index))) {
            index++;
        }
        return index;
    }

    private static int skipWhitespaceAndCommas(String s, int index) {
        while (index < s.length() && (Character.isWhitespace(s.charAt(index)) || s.charAt(index) == ',')) {
            index++;
        }
        return index;
    }

    private static ParsedToken readString(String s, int startQuoteIndex) {
        StringBuilder sb = new StringBuilder();
        int i = startQuoteIndex + 1;
        while (i < s.length()) {
            char c = s.charAt(i);
            if (c == '\\' && i + 1 < s.length()) {
                char next = s.charAt(i + 1);
                switch (next) {
                    case '"':  sb.append('"');  i += 2; break;
                    case '\\': sb.append('\\'); i += 2; break;
                    case '/':  sb.append('/');  i += 2; break;
                    case 'b':  sb.append('\b'); i += 2; break;
                    case 'f':  sb.append('\f'); i += 2; break;
                    case 'n':  sb.append('\n'); i += 2; break;
                    case 'r':  sb.append('\r'); i += 2; break;
                    case 't':  sb.append('\t'); i += 2; break;
                    case 'u':
                        if (i + 5 < s.length()) {
                            String hex = s.substring(i + 2, i + 6);
                            sb.append((char) Integer.parseInt(hex, 16));
                            i += 6;
                        } else {
                            i += 2;
                        }
                        break;
                    default:
                        sb.append(next);
                        i += 2;
                }
            } else if (c == '"') {
                return new ParsedToken(sb.toString(), i + 1);
            } else {
                sb.append(c);
                i++;
            }
        }
        return new ParsedToken(sb.toString(), i);
    }

    private static class ParsedToken {
        final String value;
        final int nextIndex;

        ParsedToken(String value, int nextIndex) {
            this.value = value;
            this.nextIndex = nextIndex;
        }
    }
}
