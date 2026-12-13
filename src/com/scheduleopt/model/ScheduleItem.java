package com.scheduleopt.model;

import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * Represents a single arranged time slot within an optimized daily schedule.
 */
public class ScheduleItem {
    private int id;
    private int scheduleId;
    private int taskId;
    private int slotOrder;
    private LocalTime plannedStart;
    private LocalTime plannedEnd;
    private double optimizationScore;
    private boolean overflow;
    private String statusNote;

    // Joined task fields for frontend presentation
    private String taskTitle;
    private String category;
    private Priority priority;
    private LocalDateTime deadline;
    private int estimatedMinutes;
    private TaskStatus taskStatus;

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public int getScheduleId() { return scheduleId; }
    public void setScheduleId(int scheduleId) { this.scheduleId = scheduleId; }

    public int getTaskId() { return taskId; }
    public void setTaskId(int taskId) { this.taskId = taskId; }

    public int getSlotOrder() { return slotOrder; }
    public void setSlotOrder(int slotOrder) { this.slotOrder = slotOrder; }

    public LocalTime getPlannedStart() { return plannedStart; }
    public void setPlannedStart(LocalTime plannedStart) { this.plannedStart = plannedStart; }

    public LocalTime getPlannedEnd() { return plannedEnd; }
    public void setPlannedEnd(LocalTime plannedEnd) { this.plannedEnd = plannedEnd; }

    public double getOptimizationScore() { return optimizationScore; }
    public void setOptimizationScore(double optimizationScore) { this.optimizationScore = optimizationScore; }

    public boolean isOverflow() { return overflow; }
    public void setOverflow(boolean overflow) { this.overflow = overflow; }

    public String getStatusNote() { return statusNote; }
    public void setStatusNote(String statusNote) { this.statusNote = statusNote; }

    public String getTaskTitle() { return taskTitle; }
    public void setTaskTitle(String taskTitle) { this.taskTitle = taskTitle; }

    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }

    public Priority getPriority() { return priority; }
    public void setPriority(Priority priority) { this.priority = priority; }

    public LocalDateTime getDeadline() { return deadline; }
    public void setDeadline(LocalDateTime deadline) { this.deadline = deadline; }

    public int getEstimatedMinutes() { return estimatedMinutes; }
    public void setEstimatedMinutes(int estimatedMinutes) { this.estimatedMinutes = estimatedMinutes; }

    public TaskStatus getTaskStatus() { return taskStatus; }
    public void setTaskStatus(TaskStatus taskStatus) { this.taskStatus = taskStatus; }
}
