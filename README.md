# Intelligent Daily Schedule Optimizer

A web-based daily task management and schedule optimization application built with **HTML/CSS**, **Core Java**, **JDBC**, and **MySQL**.

## Key Features

- **User Registration & Login**: Salted PBKDF2 password hashing and HTTP session cookies.
- **Task Management (CRUD)**: Add, edit, delete, filter, search, and mark tasks as completed or pending.
- **Priority & Deadline Tracking**: Assign priorities (`HIGH`, `MEDIUM`, `LOW`), deadlines, categories, and estimated completion times (in minutes).
- **Automatic Task Arrangement**: Java scheduling engine (`ScheduleOptimizerService`) scores pending tasks by priority weight, deadline urgency, schedule slack, and duration, then arranges them into a time-blocked daily schedule within your chosen work hours (`workStart` to `workEnd`) and flags overflow or deadline risks.
- **Daily Task Summary**: Live dashboard metrics for total tasks, completed vs. pending tasks, overdue tasks, high-priority pending tasks, and completion rate.

## Tech Stack

- **Frontend**: HTML5, CSS3, Vanilla JavaScript (`web/`)
- **Backend**: Core Java (`com.sun.net.httpserver.HttpServer`, OOP architecture)
- **Database Connectivity**: JDBC (`PreparedStatement`, `lib/mysql-connector-j.jar`)
- **Database**: MySQL (`database/schema.sql`)

## Project Structure

```text
ScheduleOpt/
├── database/
│   └── schema.sql          # MySQL database & table definitions
├── lib/
│   └── mysql-connector-j.jar
├── src/com/scheduleopt/
│   ├── Main.java
│   ├── config/AppConfig.java
│   ├── db/DatabaseManager.java
│   ├── model/              # User, Task, Schedule, ScheduleItem, DailySummary, Priority, TaskStatus
│   ├── dao/                # UserDAO, TaskDAO, ScheduleDAO (JDBC PreparedStatement)
│   ├── service/            # AuthService, TaskService, ScheduleOptimizerService
│   ├── util/               # PasswordUtil, ValidationUtil, JsonUtil
│   └── web/                # ScheduleOptServer, SessionManager, HttpHelper
├── test/com/scheduleopt/
│   └── ScheduleOptimizerTest.java
├── web/
│   ├── index.html
│   ├── login.html
│   ├── register.html
│   ├── dashboard.html
│   └── css/style.css
├── db.properties
├── db.properties.example
├── build.ps1
├── run.ps1
├── run.bat
└── test.ps1
```

## Setup & Running

1. **Configure MySQL**:
   - Ensure MySQL Server is running on `localhost:3306`.
   - Edit `db.properties` and set `db.password` to your MySQL password.
   - Optionally import `database/schema.sql` manually in MySQL Workbench / CLI, or leave `db.autoInit=true` in `db.properties` to let the application create `schedule_opt_db` and its tables automatically at startup.

2. **Run Unit Tests**:
   ```powershell
   powershell -ExecutionPolicy Bypass -File .\test.ps1
   ```

3. **Start the Web Application**:
   ```powershell
   powershell -ExecutionPolicy Bypass -File .\run.ps1
   ```
   Or double-click `run.bat`.

4. **Open in Browser**:
   Visit [http://localhost:8080](http://localhost:8080).
