package com.scheduleopt.model;

/**
 * Daily productivity and task summary metrics for a user.
 */
public class DailySummary {
    private int totalTasks;
    private int completedTasks;
    private int pendingTasks;
    private int overdueTasks;
    private int dueTodayTasks;
    private int highPriorityPending;
    private int totalEstimatedMinutes;
    private int completedMinutes;
    private int pendingMinutes;
    private double completionRate;

    public int getTotalTasks() { return totalTasks; }
    public void setTotalTasks(int totalTasks) { this.totalTasks = totalTasks; }

    public int getCompletedTasks() { return completedTasks; }
    public void setCompletedTasks(int completedTasks) { this.completedTasks = completedTasks; }

    public int getPendingTasks() { return pendingTasks; }
    public void setPendingTasks(int pendingTasks) { this.pendingTasks = pendingTasks; }

    public int getOverdueTasks() { return overdueTasks; }
    public void setOverdueTasks(int overdueTasks) { this.overdueTasks = overdueTasks; }

    public int getDueTodayTasks() { return dueTodayTasks; }
    public void setDueTodayTasks(int dueTodayTasks) { this.dueTodayTasks = dueTodayTasks; }

    public int getHighPriorityPending() { return highPriorityPending; }
    public void setHighPriorityPending(int highPriorityPending) { this.highPriorityPending = highPriorityPending; }

    public int getTotalEstimatedMinutes() { return totalEstimatedMinutes; }
    public void setTotalEstimatedMinutes(int totalEstimatedMinutes) { this.totalEstimatedMinutes = totalEstimatedMinutes; }

    public int getCompletedMinutes() { return completedMinutes; }
    public void setCompletedMinutes(int completedMinutes) { this.completedMinutes = completedMinutes; }

    public int getPendingMinutes() { return pendingMinutes; }
    public void setPendingMinutes(int pendingMinutes) { this.pendingMinutes = pendingMinutes; }

    public double getCompletionRate() { return completionRate; }
    public void setCompletionRate(double completionRate) { this.completionRate = completionRate; }
}
