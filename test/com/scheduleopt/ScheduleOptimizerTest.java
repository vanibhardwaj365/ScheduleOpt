package com.scheduleopt;

import com.scheduleopt.model.DailySummary;
import com.scheduleopt.model.Priority;
import com.scheduleopt.model.Schedule;
import com.scheduleopt.model.ScheduleItem;
import com.scheduleopt.model.Task;
import com.scheduleopt.model.TaskStatus;
import com.scheduleopt.service.ScheduleOptimizerService;
import com.scheduleopt.service.TaskService;
import com.scheduleopt.util.JsonUtil;
import com.scheduleopt.util.PasswordUtil;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * Self-contained unit tests for Intelligent Daily Schedule Optimizer core logic.
 */
public class ScheduleOptimizerTest {
    private static int passed = 0;
    private static int failed = 0;

    public static void main(String[] args) {
        testPasswordHashing();
        testJsonParsing();
        testOptimizerPriorityAndDeadlineOrdering();
        testOptimizerOverflowDetection();
        testDailySummaryCalculation();

        System.out.println("Tests passed: " + passed + ", failed: " + failed);
        if (failed > 0) {
            System.exit(1);
        }
    }

    private static void testPasswordHashing() {
        String salt = PasswordUtil.generateSalt();
        String hash = PasswordUtil.hashPassword("SecretPass123", salt);
        assertTrue(PasswordUtil.verifyPassword("SecretPass123", hash, salt), "Valid password should verify");
        assertTrue(!PasswordUtil.verifyPassword("WrongPass", hash, salt), "Invalid password should fail");
    }

    private static void testJsonParsing() {
        Map<String, String> parsed = JsonUtil.parseObject(
                "{\"title\":\"Study JDBC\",\"estimatedMinutes\":45,\"priority\":\"HIGH\"}");
        assertEquals("Study JDBC", parsed.get("title"), "JSON title parsed");
        assertEquals("45", parsed.get("estimatedMinutes"), "JSON int parsed");
        assertEquals("HIGH", parsed.get("priority"), "JSON priority parsed");
    }

    private static void testOptimizerPriorityAndDeadlineOrdering() {
        LocalDate today = LocalDate.of(2026, 12, 14);
        LocalDateTime now = LocalDateTime.of(today, LocalTime.of(9, 0));

        Task lowFar = makeTask(1, "Clean desk", Priority.LOW, now.plusDays(3), 30, TaskStatus.PENDING);
        Task highSoon = makeTask(2, "Submit project", Priority.HIGH, now.plusHours(3), 60, TaskStatus.PENDING);
        Task medToday = makeTask(3, "Review notes", Priority.MEDIUM, now.plusHours(6), 45, TaskStatus.PENDING);
        Task doneTask = makeTask(4, "Already done", Priority.HIGH, now.plusHours(1), 30, TaskStatus.COMPLETED);

        Schedule schedule = ScheduleOptimizerService.optimizeTasks(
                1,
                Arrays.asList(lowFar, highSoon, medToday, doneTask),
                today,
                LocalTime.of(9, 0),
                LocalTime.of(17, 0),
                now);

        List<ScheduleItem> items = schedule.getItems();
        assertEquals(3, items.size(), "Completed tasks excluded from pending schedule");
        assertEquals(2, items.get(0).getTaskId(), "High priority urgent task scheduled first");
        assertEquals(LocalTime.of(9, 0), items.get(0).getPlannedStart(), "First slot starts at 09:00");
        assertEquals(LocalTime.of(10, 0), items.get(0).getPlannedEnd(), "First slot ends at 10:00");
        assertEquals(3, items.get(1).getTaskId(), "Medium priority task scheduled second");
        assertEquals(LocalTime.of(10, 0), items.get(1).getPlannedStart(), "Second slot starts at 10:00");
        assertEquals(1, items.get(2).getTaskId(), "Low priority far deadline task scheduled third");
        assertEquals(0, schedule.getOverflowTasks(), "All tasks fit within 8-hour window");
    }

    private static void testOptimizerOverflowDetection() {
        LocalDate today = LocalDate.of(2026, 12, 14);
        LocalDateTime now = LocalDateTime.of(today, LocalTime.of(9, 0));

        Task t1 = makeTask(1, "Deep work 1", Priority.HIGH, now.plusHours(2), 90, TaskStatus.PENDING);
        Task t2 = makeTask(2, "Deep work 2", Priority.LOW, now.plusHours(5), 60, TaskStatus.PENDING);

        Schedule schedule = ScheduleOptimizerService.optimizeTasks(
                1,
                Arrays.asList(t1, t2),
                today,
                LocalTime.of(9, 0),
                LocalTime.of(11, 0), // 120 mins window
                now);

        assertEquals(1, schedule.getOverflowTasks(), "Second task should overflow 120-min window");
        assertTrue(!schedule.getItems().get(0).isOverflow(), "First task fits");
        assertTrue(schedule.getItems().get(1).isOverflow(), "Second task marked overflow");
    }

    private static void testDailySummaryCalculation() {
        LocalDate today = LocalDate.of(2026, 12, 14);
        LocalDateTime now = LocalDateTime.of(today, LocalTime.of(12, 0));

        Task overdue = makeTask(1, "Overdue", Priority.HIGH, now.minusHours(2), 30, TaskStatus.PENDING);
        Task done = makeTask(2, "Done", Priority.MEDIUM, now.plusHours(2), 60, TaskStatus.COMPLETED);

        DailySummary summary = TaskService.computeDailySummary(Arrays.asList(overdue, done), today, now);
        assertEquals(2, summary.getTotalTasks(), "Total tasks count");
        assertEquals(1, summary.getCompletedTasks(), "Completed tasks count");
        assertEquals(1, summary.getPendingTasks(), "Pending tasks count");
        assertEquals(1, summary.getOverdueTasks(), "Overdue tasks count");
        assertEquals(1, summary.getHighPriorityPending(), "High priority pending count");
        assertEquals(90, summary.getTotalEstimatedMinutes(), "Total minutes");
    }

    private static Task makeTask(int id, String title, Priority priority, LocalDateTime deadline,
                                 int mins, TaskStatus status) {
        Task t = new Task();
        t.setId(id);
        t.setUserId(1);
        t.setTitle(title);
        t.setCategory("Test");
        t.setPriority(priority);
        t.setDeadline(deadline);
        t.setEstimatedMinutes(mins);
        t.setStatus(status);
        return t;
    }

    private static void assertTrue(boolean condition, String msg) {
        if (condition) {
            passed++;
        } else {
            failed++;
            System.err.println("FAIL: " + msg);
        }
    }

    private static void assertEquals(Object expected, Object actual, String msg) {
        if ((expected == null && actual == null) || (expected != null && expected.equals(actual))) {
            passed++;
        } else {
            failed++;
            System.err.println("FAIL: " + msg + " (expected=" + expected + ", actual=" + actual + ")");
        }
    }
}
