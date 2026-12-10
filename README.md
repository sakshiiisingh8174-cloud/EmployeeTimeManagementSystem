# Employee Time Management System

A Java desktop (Swing) and CLI application for managing employee work logs, schedules, time-off requests, and reports, backed by SQLite and salted PBKDF2 authentication.

## Features

- **Graphical User Interface (Swing):** Role-based login screen, HR Manager Console (employees, time-off approvals, schedule editor, time log review, visual reports), and Employee Dashboard (log hours, request time off, view schedule, personal reports). Also supports `--cli` mode.
- **Secure Authentication & Password Storage:** Per-user accounts (`HR` and `EMPLOYEE` roles) stored in SQLite with random 16-byte salts, PBKDF2-HMAC-SHA256 (120,000 iterations), constant-time verification, password change/reset flows, and temporary lockout after 5 failed login attempts.
- **SQLite Database Integration:** Relational schema (`employees`, `users`, `schedules`, `work_logs`, `time_off_requests`) with foreign keys, WAL mode, and automatic one-time migration from legacy `employee_time_data.ser` on first launch.
- **Reports & Export Options:** Filterable reports by employee and date range with summary KPIs, a `Graphics2D` horizontal bar chart, and exports to **CSV**, **HTML (print-ready with inline SVG chart)**, **JSON**, and **TXT**.

## Requirements

- Java Development Kit (JDK 17 or newer)
- Apache Maven 3.8+

## How to Build & Run

From the repository root:

```bash
mvn package
java -jar target/employee-time-management.jar
```

Or run directly with Maven:

```bash
mvn compile exec:java
```

To run the terminal interface instead of the GUI:

```bash
java -jar target/employee-time-management.jar --cli
```

## Initial Accounts

On first run, if no accounts exist in `employee_time.db`:

- **HR Manager:** username `hr`, initial password `12345` (you will be prompted to change it on first login)
- **Employees:** username derived from full name (e.g. `john.smith`, `emily.davis`), initial password `welcome123` (prompted to change on first login)

## Data Storage

Application data is persisted in `employee_time.db` (SQLite) in the working directory. If an existing `employee_time_data.ser` file is present and `employee_time.db` has no employee records yet, existing employees, schedules, work logs, and time-off requests are imported automatically.

## Author

Name: Sakshi singh , outlook email- sakshi.25SCSE1010212@galgotiasuniversity.ac.in
Name : Tanya , outlook email - tanya.25SCSE1010115@galgotiasuniversity.ac.in
Name : varsha kashyap ,  outlook email - varsha.25SCSE1010125@galgotiasuniversity.ac.in
