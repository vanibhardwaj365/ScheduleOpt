package com.scheduleopt.model;

/**
 * Task priority levels with numeric weights used during schedule optimization.
 */
public enum Priority {
    HIGH(3, "High"),
    MEDIUM(2, "Medium"),
    LOW(1, "Low");

    private final int weight;
    private final String label;

    Priority(int weight, String label) {
        this.weight = weight;
        this.label = label;
    }

    public int getWeight() {
        return weight;
    }

    public String getLabel() {
        return label;
    }

    public static Priority fromString(String value) {
        if (value == null) {
            return MEDIUM;
        }
        switch (value.trim().toUpperCase()) {
            case "HIGH":
                return HIGH;
            case "LOW":
                return LOW;
            case "MEDIUM":
            default:
                return MEDIUM;
        }
    }
}
