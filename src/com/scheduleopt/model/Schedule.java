package com.scheduleopt.model;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Represents an optimized daily schedule generated for a user on a given date.
 */
public class Schedule {
    private int id;
    private int userId;
    private LocalDate scheduleDate;
    private LocalTime workStart;
    private LocalTime workEnd;
    private int totalTasks;
    private int scheduledMinutes;
    private int overflowTasks;
    private LocalDateTime generatedAt;
    private List<ScheduleItem> items = new ArrayList<>();

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public int getUserId() { return userId; }
    public void setUserId(int userId) { this.userId = userId; }

    public LocalDate getScheduleDate() { return scheduleDate; }
    public void setScheduleDate(LocalDate scheduleDate) { this.scheduleDate = scheduleDate; }

    public LocalTime getWorkStart() { return workStart; }
    public void setWorkStart(LocalTime workStart) { this.workStart = workStart; }

    public LocalTime getWorkEnd() { return workEnd; }
    public void setWorkEnd(LocalTime workEnd) { this.workEnd = workEnd; }

    public int getTotalTasks() { return totalTasks; }
    public void setTotalTasks(int totalTasks) { this.totalTasks = totalTasks; }

    public int getScheduledMinutes() { return scheduledMinutes; }
    public void setScheduledMinutes(int scheduledMinutes) { this.scheduledMinutes = scheduledMinutes; }

    public int getOverflowTasks() { return overflowTasks; }
    public void setOverflowTasks(int overflowTasks) { this.overflowTasks = overflowTasks; }

    public LocalDateTime getGeneratedAt() { return generatedAt; }
    public void setGeneratedAt(LocalDateTime generatedAt) { this.generatedAt = generatedAt; }

    public List<ScheduleItem> getItems() { return items; }
    public void setItems(List<ScheduleItem> items) { this.items = items; }
}
