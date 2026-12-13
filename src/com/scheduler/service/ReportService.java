package com.scheduler.service;

import com.scheduler.model.Task;
import com.scheduler.util.JsonUtil;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Stream-based reports and CSV file export. */
public class ReportService {

    public Map<String, Long> countByCategory(List<Task> tasks) {
        return tasks.stream()
                .collect(Collectors.groupingBy(Task::getCategory, TreeMap::new, Collectors.counting()));
    }

    public Map<String, Integer> pendingMinutesByPriority(List<Task> tasks) {
        return tasks.stream()
                .filter(this::isPending)
                .collect(Collectors.groupingBy(Task::getPriority, TreeMap::new,
                        Collectors.summingInt(Task::getEstimatedMinutes)));
    }

    public List<Task> overdue(List<Task> tasks, LocalDateTime now) {
        return tasks.stream()
                .filter(this::isPending)
                .filter(t -> t.getDeadline() != null && t.getDeadline().isBefore(now))
                .sorted(Comparator.comparing(Task::getDeadline))
                .toList();
    }

    public String toJson(List<Task> tasks, LocalDateTime now) {
        return "{\"countByCategory\":" + mapToJson(countByCategory(tasks))
                + ",\"pendingMinutesByPriority\":" + mapToJson(pendingMinutesByPriority(tasks))
                + ",\"overdue\":" + overdue(tasks, now).stream().map(Task::toJson)
                        .collect(Collectors.joining(",", "[", "]"))
                + "}";
    }

    public String toCsv(List<Task> tasks) {
        Stream<String> header = Stream.of("id,title,priority,category,deadline,minutes,status");
        Stream<String> rows = tasks.stream().map(t -> Stream.of(
                        String.valueOf(t.getId()), t.getTitle(), t.getPriority(), t.getCategory(),
                        String.valueOf(t.getDeadline()), String.valueOf(t.getEstimatedMinutes()),
                        t.getStatus())
                .map(ReportService::csvCell)
                .collect(Collectors.joining(",")));
        return Stream.concat(header, rows).collect(Collectors.joining("\n", "", "\n"));
    }

    /** File persistence: writes the CSV report to disk. */
    public Path export(List<Task> tasks, Path file) throws IOException {
        if (file.getParent() != null) Files.createDirectories(file.getParent());
        return Files.writeString(file, toCsv(tasks), StandardCharsets.UTF_8);
    }

    private boolean isPending(Task t) {
        return "PENDING".equals(t.getStatus());
    }

    private static String csvCell(String value) {
        String v = value == null ? "" : value;
        // Stop spreadsheet programs treating user text as a formula
        if (!v.isEmpty() && "=+-@".indexOf(v.charAt(0)) >= 0) v = "'" + v;
        return "\"" + v.replace("\"", "\"\"") + "\"";
    }

    private static String mapToJson(Map<String, ? extends Number> map) {
        return map.entrySet().stream()
                .map(e -> String.format(Locale.ROOT, "\"%s\":%d",
                        JsonUtil.escape(e.getKey()), e.getValue().longValue()))
                .collect(Collectors.joining(",", "{", "}"));
    }
}
