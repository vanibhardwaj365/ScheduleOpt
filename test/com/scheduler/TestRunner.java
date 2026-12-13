package com.scheduler;

import com.scheduler.config.DBConnection;
import com.scheduler.dao.TaskDao;
import com.scheduler.dao.UserDao;
import com.scheduler.exception.ValidationException;
import com.scheduler.model.Task;
import com.scheduler.model.User;
import com.scheduler.service.ReportService;
import com.scheduler.service.ScheduleOptimizer;
import com.scheduler.service.SessionManager;
import com.scheduler.util.JsonUtil;
import com.scheduler.util.TaskValidator;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** Dependency-free tests. Run with argument "db" to include MySQL tests. */
public class TestRunner {
    private static int passed;
    private static int failed;
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 1, 10, 9, 0);

    public static void main(String[] args) throws Exception {
        validation();
        jsonParsing();
        optimizer();
        reports();
        sessions();
        if (args.length > 0 && args[0].equals("db")) database();
        System.out.println("\n" + passed + " passed, " + failed + " failed");
        System.exit(failed == 0 ? 0 : 1);
    }

    private static void validation() {
        check("valid task accepted", !rejects(task("A", "HIGH", 30, NOW)));
        check("blank title rejected", rejects(task(" ", "HIGH", 30, NOW)));
        check("unknown priority rejected", rejects(task("A", "URGENT", 30, NOW)));
        check("zero minutes rejected", rejects(task("A", "LOW", 0, NOW)));
        check("missing deadline rejected", rejects(task("A", "LOW", 10, null)));
    }

    private static void jsonParsing() {
        String parsed = JsonUtil.parseJsonMap("{\"title\":\"Read \\\"Java\\\" notes\"}").get("title");
        check("quotes inside a title are kept", "Read \"Java\" notes".equals(parsed));
        check("negative numbers are read",
                "-5".equals(JsonUtil.parseJsonMap("{\"n\":-5}").get("n")));
    }

    private static void optimizer() {
        List<Task> tasks = new ArrayList<>(List.of(
                task("low", "LOW", 30, NOW.plusDays(3)),
                task("overdue", "MEDIUM", 30, NOW.minusHours(1)),
                task("high", "HIGH", 60, NOW.plusDays(3))));
        new ScheduleOptimizer().allocate(tasks, NOW, 10, null);
        check("overdue task first", tasks.get(0).getTitle().equals("overdue"));
        check("high before low", tasks.get(1).getTitle().equals("high"));
        check("buffer applied between slots",
                tasks.get(1).getScheduledStart().equals(tasks.get(0).getScheduledEnd().plusMinutes(10)));
        check("deadline risk flagged", tasks.get(0).isDeadlineRisk());
    }

    private static void reports() throws Exception {
        ReportService service = new ReportService();
        List<Task> tasks = List.of(
                task("=1+1", "HIGH", 30, NOW.minusHours(1)),
                task("b", "HIGH", 45, NOW.plusHours(1)));
        check("category count", service.countByCategory(tasks).get("GENERAL") == 2L);
        check("pending minutes", service.pendingMinutesByPriority(tasks).get("HIGH") == 75);
        check("overdue filter", service.overdue(tasks, NOW).size() == 1);
        Path file = Files.createTempFile("report", ".csv");
        service.export(tasks, file);
        check("CSV file written", Files.readAllLines(file).size() == 3);
        check("CSV formula neutralised", Files.readString(file).contains("\"'=1+1\""));
        Files.delete(file);
    }

    private static void sessions() {
        String token = SessionManager.create(7);
        check("token resolves to user", SessionManager.userIdFor(token) == 7);
        check("fake token rejected", SessionManager.userIdFor("7") == -1);
    }

    private static void database() throws Exception {
        DBConnection.initializeDatabase();
        UserDao users = new UserDao();
        TaskDao dao = new TaskDao();
        String name = "test" + System.nanoTime();
        User user = new User();
        user.setUsername(name);
        user.setPassword("secret123");
        user.setEmail(name + "@example.com");
        check("DB: register", users.register(user));
        try {
            check("DB: login", users.login(name, "secret123") != null);
            check("DB: wrong password", users.login(name, "nope") == null);
            check("DB: stored hash is not a password",
                    users.login(name, UserDao.hashPassword("secret123")) == null);
            Task t = task("Robert'); DROP TABLE tasks;--", "HIGH", 30, LocalDateTime.now().plusDays(1));
            t.setUserId(user.getId());
            check("DB: create (SQL injection stored as text)", dao.createTask(t));
            check("DB: read back", dao.getTaskById(t.getId(), user.getId()).getTitle().equals(t.getTitle()));
            check("DB: other user cannot read", dao.getTaskById(t.getId(), user.getId() + 1) == null);
            t.setTitle("Updated");
            check("DB: update", dao.updateTask(t));
            new ScheduleOptimizer(dao).optimizeSchedule(user.getId());
            check("DB: schedule saved", dao.getTaskById(t.getId(), user.getId()).getScheduledStart() != null);
            check("DB: toggle", dao.toggleTaskStatus(t.getId(), user.getId()));
            check("DB: summary", dao.getScheduleSummary(user.getId()).getCompletedTasks() == 1);
            check("DB: delete", dao.deleteTask(t.getId(), user.getId()));
        } finally {
            try (var conn = DBConnection.getConnection();
                 var stmt = conn.prepareStatement("DELETE FROM users WHERE id = ?")) {
                stmt.setInt(1, user.getId());
                stmt.executeUpdate();
            }
        }
    }

    private static Task task(String title, String priority, int minutes, LocalDateTime deadline) {
        return new Task(0, 1, title, "", priority, "GENERAL", deadline, minutes, "PENDING");
    }

    private static boolean rejects(Task task) {
        try {
            TaskValidator.validate(task);
            return false;
        } catch (ValidationException e) {
            return true;
        }
    }

    private static void check(String name, boolean ok) {
        if (ok) passed++; else failed++;
        System.out.println((ok ? "PASS  " : "FAIL  ") + name);
    }
}
