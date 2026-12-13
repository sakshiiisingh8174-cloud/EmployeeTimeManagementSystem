# Employee Time Management System

A Java-based desktop application for managing employee records, work logs, schedules, time-off requests, and reports. The application provides role-based workflows for HR Managers and Employees through a Java Swing graphical interface, with an optional command-line mode.

**Project type:** Java desktop application  
**Language:** Java 17  
**User interface:** Java Swing  
**Database:** SQLite  
**Build tool:** Apache Maven

---

## Table of Contents

- [Project Overview](#project-overview)
- [Features](#features)
- [User Roles](#user-roles)
- [Technology Stack](#technology-stack)
- [System Architecture](#system-architecture)
- [Application Workflow](#application-workflow)
- [User Interface Design](#user-interface-design)
- [Database Design](#database-design)
- [Database Connectivity](#database-connectivity)
- [Project Structure](#project-structure)
- [System Requirements](#system-requirements)
- [Installation and Setup](#installation-and-setup)
- [Running the Application](#running-the-application)
- [Security](#security)
- [Future Enhancements](#future-enhancements)
- [Project Team](#project-team)

---

## Project Overview

The Employee Time Management System (ETMS) is designed to organise employee time-related activities in one desktop application. HR Managers can manage employee records, review work logs, maintain schedules, process time-off requests, and generate reports. Employees can record working hours, request time off, view their schedules, and access personal reports.

Application data is stored locally in an SQLite database. The project supports both a graphical user interface (GUI) and a command-line interface (CLI).

## Features

### HR Manager

- Manage employee records.
- Review employee work logs.
- Create and edit employee schedules.
- Review and process time-off requests.
- Generate reports with employee and date-range filters.
- View summary KPIs and graphical reports.
- Export reports in CSV, HTML, JSON, and TXT formats.

### Employee

- Access an employee dashboard.
- Record working hours.
- Submit time-off requests.
- View assigned schedules.
- View personal work reports.

### Application

- Java Swing graphical user interface.
- Optional command-line mode using `--cli`.
- SQLite database for local data persistence.
- One-time migration from the legacy `employee_time_data.ser` file under the application's migration conditions.

## User Roles

| Role | Main responsibilities |
|---|---|
| HR Manager | Employee management, schedule management, work-log review, time-off request processing, and reporting |
| Employee | Working-hour logging, time-off requests, schedule viewing, and personal reports |

## Technology Stack

| Technology | Purpose |
|---|---|
| Java 17 | Core application development |
| Java Swing | Desktop graphical user interface |
| SQLite | Local relational database |
| SQLite JDBC | Connectivity between Java and SQLite |
| Apache Maven | Build and dependency management |
| PBKDF2-HMAC-SHA256 | Password hashing |

---

## System Architecture

The application uses a desktop-based architecture. Users interact with the Swing interface or CLI. Application logic processes requests and uses the SQLite JDBC driver to read from and write to the local SQLite database.

```mermaid
flowchart TD
    U[HR Manager / Employee] --> UI[Java Swing UI]
    U --> CLI[Optional CLI]
    UI --> APP[Application Logic]
    CLI --> APP
    APP --> MOD[Employee, Work Log, Schedule, Leave and Report Modules]
    MOD --> JDBC[SQLite JDBC Driver]
    JDBC --> DB[(SQLite Database)]
```

## Application Workflow

```mermaid
flowchart TD
    A[Launch Application] --> B[Login]
    B --> C[Role Verification]
    C --> D{User Role}
    D -->|HR Manager| E[HR Manager Console]
    D -->|Employee| F[Employee Dashboard]
    E --> G[Manage Employees, Schedules, Work Logs, Requests and Reports]
    F --> H[Log Hours, Request Time Off and View Schedule]
    G --> I[(SQLite Database)]
    H --> I
```

## User Interface Design

The desktop interface is built with Java Swing and provides separate role-based screens.

- **Login screen:** Provides the entry point for user authentication.
- **HR Manager Console:** Groups employee management, schedule editing, time-off approvals, work-log review, and reporting functions.
- **Employee Dashboard:** Provides access to work-hour logging, time-off requests, schedule viewing, and personal reports.
- **Reports interface:** Supports employee and date-range filtering, summary indicators, a graphical report, and export options.
- **CLI mode:** Provides a terminal-based alternative when the application is started with the `--cli` argument.

The interface is organised around the tasks available to each role, so HR Managers and Employees are presented with the relevant functions.

---

## Database Design

The application uses an SQLite relational database named `employee_time.db`. The documented database schema contains the following main tables:

| Table | Purpose |
|---|---|
| `employees` | Stores employee information |
| `users` | Stores user account and role information used for authentication |
| `schedules` | Stores employee schedule information |
| `work_logs` | Stores employee working-hour records |
| `time_off_requests` | Stores employee time-off requests and their status |

### Conceptual Entity Relationship

The following diagram illustrates the main data associations at a conceptual level. It is not a column-by-column ER diagram.

```mermaid
erDiagram
    EMPLOYEES ||--o{ SCHEDULES : has
    EMPLOYEES ||--o{ WORK_LOGS : records
    EMPLOYEES ||--o{ TIME_OFF_REQUESTS : submits
    USERS }o..|| EMPLOYEES : account_for
```

The application uses relational associations and foreign-key support to maintain consistency between related records. User accounts also distinguish the `HR` and `EMPLOYEE` roles.

> **Note:** This section describes the documented entities and their intended associations. Refer to the database schema implemented in the source code for exact column names, constraints, and foreign-key definitions.

## Database Connectivity

Java communicates with the SQLite database through the SQLite JDBC driver.

The general data flow is:

1. The user performs an action in the Swing interface or CLI.
2. The application logic validates and processes the request.
3. The relevant database operation is performed through SQLite JDBC.
4. SQLite reads or updates the local `employee_time.db` file.
5. The application displays the result to the user.

No separate database server is required for the local SQLite setup.

## Project Structure

The repository is organised with a Maven configuration file at the root and the Java application source in the configured source directory.

```text
EmployeeTimeManagementSystem/
├── EmployeeTimeManagementSystems/
│   └── EmployeeTimeManagementSystem/   # Java application source directory
├── .gitignore
├── pom.xml                             # Maven build and dependency configuration
└── README.md                           # Project documentation
```

The `pom.xml` configures Java 17, the SQLite JDBC dependency, the Maven execution entry point, and packaging of the runnable application.

---

## System Requirements

Install the following before building the project:

- **JDK 17 or newer**
- **Apache Maven 3.8 or newer**
- Windows, Linux, or macOS
- An IDE such as IntelliJ IDEA, Eclipse, or Visual Studio Code (optional)

Verify that Java and Maven are available:

```bash
java -version
mvn -version
```

## Installation and Setup

### 1. Clone the repository

```bash
git clone https://github.com/sakshiiisingh8174-cloud/EmployeeTimeManagementSystem.git
```

### 2. Open the project directory

```bash
cd EmployeeTimeManagementSystem
```

### 3. Build the application

Run the following command from the repository root:

```bash
mvn clean package
```

Maven compiles the Java source and packages the application with its required dependencies.

## Running the Application

### Option 1: Run the packaged application

After a successful build, run:

```bash
java -jar target/employee-time-management.jar
```

### Option 2: Run through Maven

```bash
mvn compile exec:java
```

### Option 3: Run in command-line mode

```bash
java -jar target/employee-time-management.jar --cli
```

> If the JAR file is not present, run `mvn clean package` first and check the build output for errors.

## Data Storage and Migration

Application data is stored in `employee_time.db` in the application's working directory.

If a legacy `employee_time_data.ser` file is present and the SQLite database does not yet contain employee records, the application can import existing employee, schedule, work-log, and time-off request data according to its migration logic.

Keep a backup of the database file if you need to preserve local application data.

## Security

The project documentation describes the following authentication protections:

- Separate `HR` and `EMPLOYEE` roles.
- Random per-user salts for password storage.
- PBKDF2-HMAC-SHA256 password hashing.
- Constant-time password verification.
- Temporary lockout after repeated failed login attempts.
- Password change and reset flows.

For security, do not publish real passwords or private account information in the repository. Any initial credentials should be changed during the first login when the application prompts the user to do so.

## Future Enhancements

Possible areas for future development include:

- Cloud database support for centralised access.
- Email notifications for time-off requests and approvals.
- Additional analytics and custom report filters.
- Integration with attendance devices.
- A mobile companion application.
- Expanded automated testing.

## Project Team

This project was developed by:

- **Sakshi Singh**
- **Tanya**
- **Varsha Kashyap**

**Department:** Computer Science and Engineering  
**Section:** 19
