package com.scheduler.util;

import com.scheduler.exception.ValidationException;
import com.scheduler.model.Task;

import java.util.Set;

/** One place for all task input rules. */
public final class TaskValidator {
    private static final Set<String> PRIORITIES = Set.of("HIGH", "MEDIUM", "LOW");
    private static final Set<String> STATUSES = Set.of("PENDING", "COMPLETED");
    private static final int MAX_MINUTES = 1440;

    private TaskValidator() {}

    public static void validate(Task task) {
        String title = task.getTitle();
        require(title != null && !title.isBlank(), "Title is required.");
        require(title.trim().length() <= 200, "Title must be at most 200 characters.");
        require(task.getCategory().length() <= 50, "Category must be at most 50 characters.");
        require(task.getDeadline() != null, "Deadline is required.");
        require(task.getPriority() != null && PRIORITIES.contains(task.getPriority()),
                "Priority must be HIGH, MEDIUM or LOW.");
        require(task.getStatus() != null && STATUSES.contains(task.getStatus()),
                "Status must be PENDING or COMPLETED.");
        require(task.getEstimatedMinutes() > 0 && task.getEstimatedMinutes() <= MAX_MINUTES,
                "Estimated minutes must be between 1 and " + MAX_MINUTES + ".");
    }

    /** Parses a whole number, rejecting bad text instead of silently ignoring it. */
    public static int parseInt(String value, String field) {
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException e) {
            throw new ValidationException(field + " must be a whole number.");
        }
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new ValidationException(message);
    }
}
