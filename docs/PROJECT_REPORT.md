# Intelligent Daily Schedule Optimizer: Project Report

## 1. Problem definition
People with several deadlines often choose the wrong task first. This system stores tasks per user, ranks them by priority, urgency and duration, and assigns each pending task a time slot.

## 2. Use cases (actor: registered user)
| Use case | Input | Result |
|---|---|---|
| Register / log in | username, email, password | account, session token |
| Add / edit / delete task | title, deadline, priority, minutes | row changed in `tasks` |
| Complete a task | task id | status toggled |
| Optimize schedule | buffer, start time | ordered time slots saved |
| View summary and reports | none | counts, pending minutes, overdue list |
| Export CSV | none | file in `exports/` and download |
| AI quick add / advice | free text | task or advice (local fallback without a key) |

## 3. Architecture and data flow
    Browser (web/) -> controller -> service -> dao -> MySQL

| Package | Responsibility |
|---|---|
| `controller` | HTTP handlers; `BaseHandler` holds login check and error handling |
| `service` | `ScheduleOptimizer`, `ReportService`, `SessionManager` |
| `dao` | all SQL, using `PreparedStatement` |
| `model` | `User`, `Task`, `ScheduleSummary` |
| `util`, `exception`, `config` | JSON, validation, custom exception, JDBC setup |

Example (optimize): the browser sends `POST /api/schedule/optimize` with a token. The handler finds the user, the DAO loads pending tasks, the optimizer scores and sorts them, the DAO saves the slots in one batch transaction, and JSON goes back.

## 4. Database design
    users (1) ----< (many) tasks

**users**: id (PK), username (unique), password (SHA-256 hash), email (unique), full_name, created_at

**tasks**: id (PK), user_id (FK, cascade delete), title, description, priority, category, deadline, estimated_minutes (CHECK > 0), status, scheduled_start, scheduled_end, created_at, updated_at

Index `(user_id, status, deadline)` serves the pending-task query. `database.sql` is the only schema definition; the application runs it at startup.

## 5. Collections, persistence, streams, concurrency
| Topic | Where | Why |
|---|---|---|
| `List<Task>` | DAO, optimizer | keeps order, sortable |
| `Comparable` | `Task` | highest score first |
| `Map` / `TreeMap` | reports, JSON parsing | grouping and lookup by key |
| `Set` | `TaskValidator` | allowed priority and status values |
| `ConcurrentHashMap` | `SessionManager` | shared safely between threads |
| JDBC | `dao` | permanent storage |
| File I/O | `ReportService.export` | CSV report |
| Streams | `ReportService` | filter, sorted, groupingBy, counting, summingInt, joining |
| Thread pool | `Main` | serves up to 10 requests at once |
| `CompletableFuture` | `ReportHandler` | loads tasks while the summary query runs |

## 6. Scoring
`score = priority weight (300/150/50) + urgency weight - 0.15 x minutes`

Urgency is highest for overdue tasks (800 or more), then rises as the deadline approaches. This is a greedy heuristic, so it does not guarantee that every deadline is met; late slots are flagged as a risk.

## 7. Testing and refinement
Run `test.bat` (no database) or `test.bat db` (needs MySQL). Last run: **30 passed, 0 failed**, using Java 21 and MariaDB with the MySQL connector. Run it on your MySQL to record your own evidence.

| Defect found | Fix |
|---|---|
| Any user's tasks readable by changing the `X-User-Id` header | random session tokens |
| Stored password hash accepted as a password | hash comparison only |
| Titles containing quotes were cut off | corrected JSON parsing |
| Bad numbers silently ignored | `TaskValidator` returns HTTP 400 |
| Database error text sent to the browser | generic message, details logged |
| Failed batch save had no rollback | added rollback |
| Overdue count mixed database and Java clocks | Java time passed as a parameter |
| Headers, login check and responses repeated in handlers | `BaseHandler` |
| Schema written twice | Java reads `database.sql` |

## 8. Code walkthrough order
`Main` -> `DBConnection` -> `AuthHandler` / `UserDao` -> `TaskHandler` / `TaskValidator` / `TaskDao` -> `ScheduleOptimizer` -> `ReportService` -> `TestRunner`

## 9. Viva questions
- **Why PreparedStatement?** Values are sent as parameters, so input cannot change the SQL. A test stores an injection string as plain text.
- **Why try-with-resources?** Connections and statements close even when an exception occurs.
- **Why a transaction?** A batch of schedule updates succeeds or fails as a whole.
- **Why a DAO layer?** SQL stays in one place, apart from HTTP and scheduling logic.
- **Why ConcurrentHashMap?** A plain HashMap is not safe when several threads write to it.

## 10. Limitations and future work
Unsalted SHA-256 (use BCrypt or PBKDF2), no HTTPS, sessions lost on restart and never expiring, no connection pool, a minimal hand-written JSON parser.
