# Intelligent Daily Schedule Optimizer

A web-based daily task management and schedule optimization application built with **HTML/CSS**, **Core Java**, **JDBC**, and **MySQL**.

## Key Features

- **User Registration & Login**: Salted PBKDF2 password hashing and HTTP session cookies.
- **Task Management (CRUD)**: Add, edit, delete, filter, search, and mark tasks as completed or pending.
- **Task Export**: Export the currently filtered task list as a spreadsheet-friendly CSV file.
- **Priority & Deadline Tracking**: Assign priorities (`HIGH`, `MEDIUM`, `LOW`), deadlines, categories, and estimated completion times (in minutes).
- **Automatic Task Arrangement**: Java scheduling engine (`ScheduleOptimizerService`) scores pending tasks by priority weight, deadline urgency, schedule slack, and duration, then arranges them into a time-blocked daily schedule within your chosen work hours (`workStart` to `workEnd`) and flags overflow or deadline risks.
- **Printable Daily Plan**: Print a clean, schedule-only version of an optimized day.
- **Daily Task Summary**: Live dashboard metrics for total tasks, completed vs. pending tasks, overdue tasks, high-priority pending tasks, and completion rate.
- **Responsive Dashboard**: Clear summary cards and layouts that adapt to smaller screens.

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

### Requirements

- Java Development Kit (JDK) 17 or later
- MySQL Server 8.0 or later
- Windows PowerShell (the supplied scripts use PowerShell)

1. **Configure MySQL**:
   - Ensure MySQL Server is running on `localhost:3306`.
   - Copy `db.properties.example` to `db.properties`, then set `db.user` and `db.password` to your MySQL credentials.
   - Leave `db.autoInit=true` to let the application create `schedule_opt_db` and its tables at startup. Alternatively, import `database/schema.sql` manually.

2. **Run Unit Tests**:
   ```powershell
   powershell -ExecutionPolicy Bypass -File .\test.ps1
   ```

3. **Start the Web Application**:
   ```powershell
   powershell -ExecutionPolicy Bypass -File .\run.ps1
   ```
   Or double-click `run.bat`. Keep this terminal window open while using the app.

4. **Open in Browser**:
   Visit [http://localhost:8080](http://localhost:8080). Sign in with the demo account (`demo` / `demo123`) or register a new account.

### Dashboard Upgrades

- Use **Export CSV** above the task list to download the tasks currently shown by the selected filter and search.
- Generate a schedule, then choose **Print Schedule** to print or save a clean copy as PDF from your browser's print dialog.

### GitHub Safety

`db.properties` contains local database credentials and is excluded by `.gitignore`. Do not commit it; commit `db.properties.example` instead.
