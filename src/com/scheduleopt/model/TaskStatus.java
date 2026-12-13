package com.scheduleopt.model;

/**
 * Lifecycle status of a daily task.
 */
public enum TaskStatus {
    PENDING,
    COMPLETED;

    public static TaskStatus fromString(String value) {
        if (value != null && "COMPLETED".equalsIgnoreCase(value.trim())) {
            return COMPLETED;
        }
        return PENDING;
    }
}
