package com.scheduleopt.service;

import com.scheduleopt.dao.ScheduleDAO;
import com.scheduleopt.dao.TaskDAO;
import com.scheduleopt.model.Priority;
import com.scheduleopt.model.Schedule;
import com.scheduleopt.model.ScheduleItem;
import com.scheduleopt.model.Task;
import com.scheduleopt.model.TaskStatus;
import java.sql.SQLException;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Intelligent Daily Schedule Optimizer engine.
 * Arranges pending tasks automatically by combining priority weight, deadline urgency,
 * schedule slack, and estimated completion duration into a daily time-blocked plan.
 */
public class ScheduleOptimizerService {
    private final TaskDAO taskDAO;
    private final ScheduleDAO scheduleDAO;

    public ScheduleOptimizerService(TaskDAO taskDAO, ScheduleDAO scheduleDAO) {
        this.taskDAO = taskDAO;
        this.scheduleDAO = scheduleDAO;
    }

    public Schedule getSavedSchedule(int userId, LocalDate date) throws SQLException {
        return scheduleDAO.findByUserAndDate(userId, date);
    }

    public Schedule generateAndSaveSchedule(int userId, LocalDate scheduleDate,
                                            LocalTime workStart, LocalTime workEnd) throws SQLException {
        if (workStart == null || workEnd == null || !workEnd.isAfter(workStart)) {
            throw new IllegalArgumentException("Daily end time must be after start time.");
        }
        List<Task> pendingTasks = taskDAO.findPendingByUser(userId);
        Schedule optimized = optimizeTasks(userId, pendingTasks, scheduleDate, workStart, workEnd, LocalDateTime.now());
        return scheduleDAO.saveSchedule(optimized);
    }

    /**
     * Pure Java scheduling algorithm that scores, prioritizes, and time-blocks tasks.
     */
    public static Schedule optimizeTasks(int userId, List<Task> tasks, LocalDate scheduleDate,
                                         LocalTime workStart, LocalTime workEnd, LocalDateTime referenceNow) {
        List<Task> pending = new ArrayList<>();
        for (Task task : tasks) {
            if (task.getStatus() == TaskStatus.PENDING) {
                pending.add(task);
            }
        }

        LocalDateTime scheduleStartDt = LocalDateTime.of(scheduleDate, workStart);
        LocalDateTime effectiveRef = referenceNow.isAfter(scheduleStartDt) ? referenceNow : scheduleStartDt;

        List<ScoredTask> scored = new ArrayList<>();
        for (Task task : pending) {
            double score = calculateOptimizationScore(task, effectiveRef);
            scored.add(new ScoredTask(task, score));
        }

        scored.sort(Comparator
                .comparingDouble(ScoredTask::getScore).reversed()
                .thenComparing(st -> st.task.getDeadline(), Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparingInt(st -> -st.task.getPriority().getWeight())
                .thenComparingInt(st -> st.task.getEstimatedMinutes())
                .thenComparingInt(st -> st.task.getId()));

        Schedule schedule = new Schedule();
        schedule.setUserId(userId);
        schedule.setScheduleDate(scheduleDate);
        schedule.setWorkStart(workStart);
        schedule.setWorkEnd(workEnd);
        schedule.setTotalTasks(scored.size());

        List<ScheduleItem> items = new ArrayList<>();
        LocalTime cursor = workStart;
        int scheduledMinutes = 0;
        int overflowCount = 0;
        int order = 1;

        for (ScoredTask st : scored) {
            Task task = st.task;
            int duration = Math.max(5, task.getEstimatedMinutes());
            ScheduleItem item = new ScheduleItem();
            item.setTaskId(task.getId());
            item.setSlotOrder(order++);
            item.setOptimizationScore(st.score);
            item.setTaskTitle(task.getTitle());
            item.setCategory(task.getCategory());
            item.setPriority(task.getPriority());
            item.setDeadline(task.getDeadline());
            item.setEstimatedMinutes(duration);
            item.setTaskStatus(task.getStatus());

            long remainingWindowMinutes = Duration.between(cursor, workEnd).toMinutes();
            if (remainingWindowMinutes >= duration) {
                LocalTime slotEnd = cursor.plusMinutes(duration);
                item.setPlannedStart(cursor);
                item.setPlannedEnd(slotEnd);
                item.setOverflow(false);
                item.setStatusNote(buildStatusNote(task, scheduleDate, slotEnd, referenceNow, false));
                cursor = slotEnd;
                scheduledMinutes += duration;
            } else {
                item.setPlannedStart(null);
                item.setPlannedEnd(null);
                item.setOverflow(true);
                item.setStatusNote(buildStatusNote(task, scheduleDate, null, referenceNow, true));
                overflowCount++;
            }
            items.add(item);
        }

        schedule.setScheduledMinutes(scheduledMinutes);
        schedule.setOverflowTasks(overflowCount);
        schedule.setItems(items);
        return schedule;
    }

    /**
     * Scores a task based on priority, deadline proximity, slack tightness, and duration.
     */
    public static double calculateOptimizationScore(Task task, LocalDateTime referenceTime) {
        Priority priority = task.getPriority() != null ? task.getPriority() : Priority.MEDIUM;
        double priorityScore = priority.getWeight() * 100.0;

        double urgencyScore = 0.0;
        double slackScore = 0.0;

        if (task.getDeadline() != null) {
            long minutesUntilDeadline = Duration.between(referenceTime, task.getDeadline()).toMinutes();
            double hoursUntilDeadline = minutesUntilDeadline / 60.0;

            if (minutesUntilDeadline <= 0) {
                urgencyScore = 260.0;
            } else if (hoursUntilDeadline <= 4) {
                urgencyScore = 190.0;
            } else if (hoursUntilDeadline <= 12) {
                urgencyScore = 140.0;
            } else if (hoursUntilDeadline <= 24) {
                urgencyScore = 95.0;
            } else if (hoursUntilDeadline <= 72) {
                urgencyScore = 50.0;
            } else {
                urgencyScore = Math.max(0.0, 35.0 - (hoursUntilDeadline / 24.0));
            }

            if (minutesUntilDeadline > 0) {
                double ratio = (double) task.getEstimatedMinutes() / minutesUntilDeadline;
                slackScore = Math.min(40.0, ratio * 40.0);
            } else {
                slackScore = 40.0;
            }
        }

        // Shorter tasks get a subtle tie-breaking boost to maximize daily completions
        double quickWinBonus = Math.max(0.0, 15.0 - (task.getEstimatedMinutes() / 15.0));

        return Math.round((priorityScore + urgencyScore + slackScore + quickWinBonus) * 100.0) / 100.0;
    }

    private static String buildStatusNote(Task task, LocalDate scheduleDate, LocalTime plannedEnd,
                                          LocalDateTime referenceNow, boolean overflow) {
        if (overflow) {
            return "Overflow: exceeds daily work window";
        }
        if (task.getDeadline() != null) {
            if (task.getDeadline().isBefore(referenceNow)) {
                return "Overdue: scheduled first for immediate action";
            }
            if (plannedEnd != null) {
                LocalDateTime plannedFinishDt = LocalDateTime.of(scheduleDate, plannedEnd);
                if (plannedFinishDt.isAfter(task.getDeadline())) {
                    return "Deadline risk: finishes after deadline";
                }
            }
        }
        return "On track";
    }

    private static final class ScoredTask {
        final Task task;
        final double score;

        ScoredTask(Task task, double score) {
            this.task = task;
            this.score = score;
        }

        double getScore() {
            return score;
        }
    }
}
