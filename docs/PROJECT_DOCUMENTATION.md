# Intelligent Daily Schedule Optimizer — Project Documentation

## 1. Project Overview

**Intelligent Daily Schedule Optimizer (`ScheduleOpt`)** is a Java-based web application that helps users organize daily activities by priority, deadline urgency, and estimated completion time. Users can register and log in, create and manage tasks, track daily completion summaries, and automatically generate an optimized, time-blocked daily schedule persisted in MySQL via JDBC.

### Core Objectives
- Replace manual daily planning with automated, score-based task prioritization and time-blocking.
- Store user accounts, tasks, and generated schedules reliably in a relational MySQL database using JDBC `PreparedStatement`.
- Provide a clean, responsive HTML5/CSS3 dashboard for task management, filtering, completion tracking, and daily schedule generation.
- Allow users to export their visible tasks and print a schedule for offline use.

---

## 2. Technology Stack

| Layer | Technology | Details |
| :--- | :--- | :--- |
| **Frontend** | HTML5, CSS3, Vanilla JavaScript | Multi-page interface (`index.html`, `login.html`, `register.html`, `dashboard.html`) styled with `web/css/style.css` |
| **Backend** | Core Java (JDK 27 compatible) | Embedded HTTP server (`com.sun.net.httpserver.HttpServer`), layered OOP architecture (`model`, `dao`, `service`, `util`, `web`) |
| **Database Connectivity** | JDBC (`mysql-connector-j.jar`) | Parameterized SQL using `PreparedStatement` and explicit JDBC transactions |
| **Database** | MySQL 8.0 | `schedule_opt_db` with 4 normalized tables (`users`, `tasks`, `schedules`, `schedule_items`) |
| **Build & Testing** | PowerShell & Batch scripts | `build.ps1`, `run.ps1`, `run.bat`, `test.ps1` with zero external framework dependencies |

---

## 3. System Architecture

The application follows a clean layered architecture separating presentation, HTTP routing, business logic, data access, and persistence:

```mermaid
flowchart TB
    UI["Frontend (HTML5 / CSS3 / JS)<br/>index.html, login.html, register.html, dashboard.html"]
    HTTP["Web Layer (com.scheduleopt.web)<br/>ScheduleOptServer, HttpHelper, SessionManager"]
    SVC["Service Layer (com.scheduleopt.service)<br/>AuthService, TaskService, ScheduleOptimizerService, DemoSeeder"]
    DAO["DAO Layer (com.scheduleopt.dao)<br/>UserDAO, TaskDAO, ScheduleDAO (JDBC PreparedStatement)"]
    DB["Database Layer (com.scheduleopt.db)<br/>DatabaseManager + AppConfig (db.properties)"]
    MYSQL[("MySQL 8.0<br/>schedule_opt_db")]

    UI -->|HTTP / JSON + Cookie| HTTP
    HTTP --> SVC
    SVC --> DAO
    DAO --> DB
    DB -->|JDBC| MYSQL
```

---

## 4. Complete Project Structure

```text
ScheduleOpt/
├── database/
│   └── schema.sql                      # MySQL database and table DDL
├── docs/
│   └── PROJECT_DOCUMENTATION.md        # Complete project documentation
├── lib/
│   └── mysql-connector-j.jar           # MySQL Connector/J JDBC driver
├── src/com/scheduleopt/
│   ├── Main.java                       # Entry point: config, schema init, demo seed, HTTP server
│   ├── config/
│   │   └── AppConfig.java              # Loads db.properties with fallback defaults
│   ├── db/
│   │   └── DatabaseManager.java        # Manages JDBC connections & auto-creates database/tables
│   ├── model/
│   │   ├── Priority.java               # Enum: HIGH (3), MEDIUM (2), LOW (1)
│   │   ├── TaskStatus.java             # Enum: PENDING, COMPLETED
│   │   ├── User.java                   # User profile, hashed credentials, work hours
│   │   ├── Task.java                   # Task attributes, priority, deadline, duration, status
│   │   ├── Schedule.java               # Daily schedule header & list of ScheduleItem slots
│   │   ├── ScheduleItem.java           # Single scheduled time slot with score & status note
│   │   └── DailySummary.java           # Aggregated daily task counts, minutes & completion %
│   ├── dao/
│   │   ├── UserDAO.java                # JDBC CRUD for users table
│   │   ├── TaskDAO.java                # JDBC CRUD for tasks table
│   │   └── ScheduleDAO.java            # Transactional JDBC persistence for schedules & items
│   ├── service/
│   │   ├── AuthService.java            # Registration, login authentication & work-hour updates
│   │   ├── TaskService.java            # Task validation, CRUD, completion toggle & daily summary
│   │   ├── ScheduleOptimizerService.java # Task scoring, sorting, time-blocking & overflow checks
│   │   └── DemoSeeder.java             # Seeds demo user (demo / demo123) if users table is empty
│   ├── util/
│   │   ├── PasswordUtil.java           # 16-byte salt + PBKDF2WithHmacSHA256 hashing & verify
│   │   ├── ValidationUtil.java         # Email, username, date/time parsing & input checks
│   │   └── JsonUtil.java               # Lightweight pure-Java JSON serializer & object parser
│   └── web/
│       ├── HttpHelper.java             # Request body reader, cookie/query parsers & JSON responses
│       ├── SessionManager.java         # In-memory token store (24-hour TTL)
│       └── ScheduleOptServer.java      # HTTP server routes static files & REST APIs on port 8080
├── test/com/scheduleopt/
│   └── ScheduleOptimizerTest.java      # Unit tests for auth, JSON, optimizer & summary logic
├── web/
│   ├── index.html                      # Landing page with live DB health & session check
│   ├── login.html                      # User login page + Demo fill button
│   ├── register.html                   # User registration page
│   ├── dashboard.html                  # Main task management & schedule optimizer workspace
│   └── css/style.css                   # Responsive stylesheet
├── db.properties                       # Local MySQL & server port configuration
├── db.properties.example               # Template configuration for version control
├── build.ps1                           # Compiles src/ into bin/
├── run.ps1                             # Builds and starts Main
├── run.bat                             # Windows double-click launcher
├── test.ps1                            # Compiles and runs ScheduleOptimizerTest
└── README.md                           # Quick start guide
```

---

## 5. MySQL Database Design

Defined in `database/schema.sql` and automatically initialized by `DatabaseManager.initializeSchemaIfEnabled()` when `db.autoInit=true`:

```mermaid
erDiagram
    users ||--o{ tasks : owns
    users ||--o{ schedules : has
    schedules ||--o{ schedule_items : contains
    tasks ||--o{ schedule_items : assigned_to

    users {
        INT id PK
        VARCHAR full_name
        VARCHAR username UK
        VARCHAR email UK
        VARCHAR password_hash
        VARCHAR salt
        TIME work_start_time
        TIME work_end_time
        TIMESTAMP created_at
    }

    tasks {
        INT id PK
        INT user_id FK
        VARCHAR title
        TEXT description
        VARCHAR category
        ENUM priority
        DATETIME deadline
        INT estimated_minutes
        ENUM status
        DATETIME completed_at
        TIMESTAMP created_at
        TIMESTAMP updated_at
    }

    schedules {
        INT id PK
        INT user_id FK
        DATE schedule_date
        TIME work_start
        TIME work_end
        INT total_tasks
        INT scheduled_minutes
        INT overflow_tasks
        TIMESTAMP generated_at
    }

    schedule_items {
        INT id PK
        INT schedule_id FK
        INT task_id FK
        INT slot_order
        TIME planned_start
        TIME planned_end
        DOUBLE optimization_score
        TINYINT is_overflow
        VARCHAR status_note
    }
```

### Table Summaries
1. **`users`**: Stores user identity, salted PBKDF2 password hash, and preferred daily work hours (`work_start_time` default `09:00:00`, `work_end_time` default `21:00:00`).
2. **`tasks`**: Stores tasks linked to `user_id` (`ON DELETE CASCADE`), `priority` (`HIGH`, `MEDIUM`, `LOW`), `deadline`, `estimated_minutes`, and `status` (`PENDING`, `COMPLETED`), indexed on `(user_id, status)` and `(deadline)`.
3. **`schedules`**: Stores one schedule summary record per `(user_id, schedule_date)` (`UNIQUE KEY uk_user_schedule_date`), recording window bounds, total tasks, scheduled minutes, and overflow task count.
4. **`schedule_items`**: Stores ordered time slots (`slot_order`) linked to `schedules` and `tasks` with `planned_start`, `planned_end`, `optimization_score`, `is_overflow`, and `status_note`.

---

## 6. Module Workflows & Algorithms

### 6.1 Startup & Auto-Seeding (`Main` + `DatabaseManager` + `DemoSeeder`)
1. `AppConfig` reads `db.url`, `db.user`, `db.password`, `server.port` (default `8080`), and `db.autoInit` (default `true`) from `db.properties`.
2. `DatabaseManager` ensures the `schedule_opt_db` database exists and runs `CREATE TABLE IF NOT EXISTS` for all four tables.
3. `DemoSeeder.seedIfEmpty(...)` checks `UserDAO.countUsers()`. When `0` users exist, it registers `demo` (`demo@scheduleopt.local`, password `demo123`) and inserts 4 sample tasks across `HIGH`, `MEDIUM`, and `LOW` priorities.
4. `ScheduleOptServer` binds to `0.0.0.0:8080` and starts serving requests.

### 6.2 User Registration & Login (`AuthService`, `PasswordUtil`, `SessionManager`)
- **Validation**: Full name (`>= 2` chars), username (`3–30` chars matching `[A-Za-z0-9_.-]`), valid email format, and password (`>= 6` chars). Duplicate usernames or emails are rejected.
- **Password Security**: `PasswordUtil` creates a 16-byte `SecureRandom` salt and hashes the password using `PBKDF2WithHmacSHA256` with `65,536` iterations and a `256`-bit key. Verification uses `MessageDigest.isEqual(...)` for constant-time comparison.
- **Session Management**: Upon login or registration, `SessionManager.createSession(userId)` generates a 32-byte URL-safe Base64 token stored in memory for 24 hours (`86400` seconds) and sets an `HttpOnly; SameSite=Lax` cookie named `SCHEDULEOPT_SID`.

### 6.3 Task Management & Daily Summary (`TaskService`)
- **Validation**: Task title is required (max `150` chars), deadline is required, and `estimatedMinutes` must be between `5` and `720`.
- **Operations**:
  - Create (`PENDING` by default)
  - Update all task fields or status
  - Toggle completion (`COMPLETED` sets `completed_at` to `LocalDateTime.now()`, `PENDING` clears `completed_at`)
  - Delete task (scoped to `user_id` so users can only modify their own tasks)
- **Daily Summary (`TaskService.computeDailySummary`)**:
  Computes:
  - `totalTasks`, `completedTasks`, `pendingTasks`
  - `overdueTasks` (pending tasks with `deadline < now`)
  - `dueTodayTasks` (tasks whose deadline date equals the target date)
  - `highPriorityPending`
  - `totalEstimatedMinutes`, `completedMinutes`, `pendingMinutes`
  - `completionRate` (`completed * 100.0 / total`)

### 6.4 Intelligent Schedule Optimizer (`ScheduleOptimizerService`)
When the user triggers schedule optimization (`POST /api/schedule/optimize`), `ScheduleOptimizerService.optimizeTasks(...)` performs four steps:

1. **Filter Pending Tasks**: Only `TaskStatus.PENDING` tasks are scheduled.
2. **Compute Optimization Score (`calculateOptimizationScore`)**:
   Each task receives a composite numeric score:
   - **Priority Weight**: `HIGH` = `300`, `MEDIUM` = `200`, `LOW` = `100` (`priority.getWeight() * 100.0`).
   - **Deadline Urgency** (based on `minutesUntilDeadline` from `effectiveRef = max(referenceNow, scheduleDate + workStart)`):
     - Overdue (`<= 0` mins): `+260.0`
     - Due within `4` hours: `+190.0`
     - Due within `12` hours: `+140.0`
     - Due within `24` hours: `+95.0`
     - Due within `72` hours: `+50.0`
     - Beyond `72` hours: `max(0.0, 35.0 - hoursUntilDeadline / 24.0)`
   - **Slack Tightness**: `min(40.0, (estimatedMinutes / minutesUntilDeadline) * 40.0)` (or `40.0` if already overdue).
   - **Quick-Win Tie-Breaker**: `max(0.0, 15.0 - estimatedMinutes / 15.0)` gives shorter tasks a slight boost when priority and urgency are equal.
3. **Deterministic Sorting**:
   Tasks are sorted by:
   1. Highest `optimizationScore` descending
   2. Earliest `deadline` ascending
   3. Highest `priority.getWeight()` descending
   4. Shortest `estimatedMinutes` ascending
   5. `task.getId()` ascending
4. **Sequential Time-Block Allocation & Persistence**:
   - Starting at `cursor = workStart`, each task is checked against `Duration.between(cursor, workEnd).toMinutes()`.
   - If it fits: `plannedStart = cursor`, `plannedEnd = cursor.plusMinutes(duration)`, `overflow = false`, and `cursor` advances to `plannedEnd`.
   - If it does not fit: `plannedStart = null`, `plannedEnd = null`, `overflow = true`, and `overflowCount` increments.
   - Status notes are assigned:
     - `"Overflow: exceeds daily work window"`
     - `"Overdue: scheduled first for immediate action"`
     - `"Deadline risk: finishes after deadline"`
     - `"On track"`
   - `ScheduleDAO.saveSchedule(...)` upserts the `schedules` record and replaces its `schedule_items` inside a single JDBC transaction (`setAutoCommit(false)` / `commit()` / `rollback()`).

---

## 7. REST API Endpoints

| Method | Endpoint | Auth | Purpose |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/health` | Public | Tests MySQL connectivity (`databaseConnected`) |
| `POST` | `/api/auth/register` | Public | Registers a user, hashes password, sets session cookie |
| `POST` | `/api/auth/login` | Public | Authenticates by username or email, sets session cookie |
| `POST` | `/api/auth/logout` | Public | Invalidates session token and clears session cookie |
| `GET` | `/api/auth/me` | Cookie | Returns logged-in user profile and work hours |
| `PUT` | `/api/user/work-hours` | Cookie | Updates `workStartTime` and `workEndTime` |
| `GET` | `/api/tasks` | Cookie | Lists all user tasks and returns `DailySummary` |
| `POST` | `/api/tasks` | Cookie | Creates a new task |
| `PUT` | `/api/tasks/{id}` | Cookie | Updates an existing task |
| `PATCH` | `/api/tasks/{id}/status` | Cookie | Marks a task `COMPLETED` or `PENDING` |
| `DELETE` | `/api/tasks/{id}` | Cookie | Deletes a task |
| `GET` | `/api/schedule?date=YYYY-MM-DD` | Cookie | Retrieves saved schedule and time slots for a date |
| `POST` | `/api/schedule/optimize` | Cookie | Runs optimizer for `date`, `workStart`, `workEnd` and saves to MySQL |

---

## 8. Setup, Running & Verification

### Configuration (`db.properties`)
```properties
db.url=jdbc:mysql://localhost:3306/schedule_opt_db?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Kolkata
db.user=root
db.password=YOUR_MYSQL_PASSWORD
server.port=8080
db.autoInit=true
```

### Commands
- **Compile & Run Unit Tests**:
  ```powershell
  powershell -ExecutionPolicy Bypass -File .\test.ps1
  ```
- **Compile & Start Server**:
  ```powershell
  powershell -ExecutionPolicy Bypass -File .\run.ps1
  ```
  (Or double-click `run.bat`.)
- **Open Application**:
  Navigate to `http://localhost:8080`. Sign in with `demo` / `demo123` (or click **Fill Demo** on `/login.html`), or register a new user at `/register.html`.

### Dashboard Enhancements
- **Task CSV export** downloads the tasks currently shown, respecting both the selected status/priority filter and search text.
- **Print Schedule** opens the browser print dialog with only the generated schedule visible; users can also choose Save as PDF.
- Dashboard summary cards and task/schedule panels have improved visual hierarchy and responsive interaction styling.

### Verified Checks
- `test.ps1` compiled 23 Java source files into `bin/` and passed all 22 assertions in `ScheduleOptimizerTest` covering password hashing, JSON parsing, priority/deadline ordering, overflow detection, and daily summary metrics.
- Live server checks confirmed `GET /` (`200`), `GET /css/style.css` (`200`), `GET /api/health` (`200`, `databaseConnected: true`), and `POST /api/auth/login` with `demo` / `demo123` (`200`).
