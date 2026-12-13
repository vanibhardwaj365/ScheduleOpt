package com.scheduleopt.service;

import com.scheduleopt.dao.TaskDAO;
import com.scheduleopt.model.DailySummary;
import com.scheduleopt.model.Priority;
import com.scheduleopt.model.Task;
import com.scheduleopt.model.TaskStatus;
import com.scheduleopt.util.ValidationUtil;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Manages task CRUD operations, completion toggling, and daily task summary metrics.
 */
public class TaskService {
    private final TaskDAO taskDAO;

    public TaskService(TaskDAO taskDAO) {
        this.taskDAO = taskDAO;
    }

    public Task createTask(int userId, String title, String description, String category,
                           Priority priority, LocalDateTime deadline, int estimatedMinutes) throws SQLException {
        validateTaskInput(title, deadline, estimatedMinutes);
        Task task = new Task();
        task.setUserId(userId);
        task.setTitle(title.trim());
        task.setDescription(description != null ? description.trim() : "");
        task.setCategory(ValidationUtil.isBlank(category) ? "General" : category.trim());
        task.setPriority(priority != null ? priority : Priority.MEDIUM);
        task.setDeadline(deadline);
        task.setEstimatedMinutes(estimatedMinutes);
        task.setStatus(TaskStatus.PENDING);
        return taskDAO.createTask(task);
    }

    public List<Task> getUserTasks(int userId) throws SQLException {
        return taskDAO.findAllByUser(userId);
    }

    public Task updateTask(int userId, int taskId, String title, String description, String category,
                           Priority priority, LocalDateTime deadline, int estimatedMinutes,
                           TaskStatus status) throws SQLException {
        Task existing = taskDAO.findByIdAndUser(taskId, userId);
        if (existing == null) {
            throw new IllegalArgumentException("Task not found.");
        }
        validateTaskInput(title, deadline, estimatedMinutes);

        existing.setTitle(title.trim());
        existing.setDescription(description != null ? description.trim() : "");
        existing.setCategory(ValidationUtil.isBlank(category) ? "General" : category.trim());
        existing.setPriority(priority != null ? priority : Priority.MEDIUM);
        existing.setDeadline(deadline);
        existing.setEstimatedMinutes(estimatedMinutes);

        TaskStatus nextStatus = status != null ? status : existing.getStatus();
        if (nextStatus == TaskStatus.COMPLETED && existing.getStatus() != TaskStatus.COMPLETED) {
            existing.setCompletedAt(LocalDateTime.now());
        } else if (nextStatus == TaskStatus.PENDING) {
            existing.setCompletedAt(null);
        }
        existing.setStatus(nextStatus);

        taskDAO.updateTask(existing);
        return taskDAO.findByIdAndUser(taskId, userId);
    }

    public Task toggleTaskCompletion(int userId, int taskId, boolean completed) throws SQLException {
        Task existing = taskDAO.findByIdAndUser(taskId, userId);
        if (existing == null) {
            throw new IllegalArgumentException("Task not found.");
        }
        TaskStatus nextStatus = completed ? TaskStatus.COMPLETED : TaskStatus.PENDING;
        taskDAO.updateStatus(taskId, userId, nextStatus);
        return taskDAO.findByIdAndUser(taskId, userId);
    }

    public boolean deleteTask(int userId, int taskId) throws SQLException {
        return taskDAO.deleteTask(taskId, userId);
    }

    public DailySummary getDailySummary(int userId, LocalDate targetDate) throws SQLException {
        List<Task> tasks = taskDAO.findAllByUser(userId);
        return computeDailySummary(tasks, targetDate, LocalDateTime.now());
    }

    public static DailySummary computeDailySummary(List<Task> tasks, LocalDate targetDate, LocalDateTime now) {
        DailySummary summary = new DailySummary();
        int total = tasks.size();
        int completed = 0;
        int pending = 0;
        int overdue = 0;
        int dueToday = 0;
        int highPriorityPending = 0;
        int totalMinutes = 0;
        int completedMinutes = 0;
        int pendingMinutes = 0;

        for (Task task : tasks) {
            int mins = Math.max(0, task.getEstimatedMinutes());
            totalMinutes += mins;

            if (task.getDeadline() != null && task.getDeadline().toLocalDate().equals(targetDate)) {
                dueToday++;
            }

            if (task.getStatus() == TaskStatus.COMPLETED) {
                completed++;
                completedMinutes += mins;
            } else {
                pending++;
                pendingMinutes += mins;
                if (task.getPriority() == Priority.HIGH) {
                    highPriorityPending++;
                }
                if (task.getDeadline() != null && task.getDeadline().isBefore(now)) {
                    overdue++;
                }
            }
        }

        summary.setTotalTasks(total);
        summary.setCompletedTasks(completed);
        summary.setPendingTasks(pending);
        summary.setOverdueTasks(overdue);
        summary.setDueTodayTasks(dueToday);
        summary.setHighPriorityPending(highPriorityPending);
        summary.setTotalEstimatedMinutes(totalMinutes);
        summary.setCompletedMinutes(completedMinutes);
        summary.setPendingMinutes(pendingMinutes);
        summary.setCompletionRate(total == 0 ? 0.0 : (completed * 100.0) / total);
        return summary;
    }

    private void validateTaskInput(String title, LocalDateTime deadline, int estimatedMinutes) {
        if (ValidationUtil.isBlank(title)) {
            throw new IllegalArgumentException("Task title is required.");
        }
        if (title.trim().length() > 150) {
            throw new IllegalArgumentException("Task title cannot exceed 150 characters.");
        }
        if (deadline == null) {
            throw new IllegalArgumentException("Valid deadline date and time are required.");
        }
        if (estimatedMinutes < 5 || estimatedMinutes > 720) {
            throw new IllegalArgumentException("Estimated time must be between 5 and 720 minutes.");
        }
    }
}
