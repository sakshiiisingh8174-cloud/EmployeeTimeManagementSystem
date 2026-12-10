Employee Time Management System

Source files (EmployeeTimeManagementSystems/EmployeeTimeManagementSystem/):
Main.java, AppFrame.java, LoginPanel.java, HrDashboardPanel.java,
EmployeeDashboardPanel.java, ReportsPanel.java, ReportChartPanel.java,
UiTheme.java, DataStore.java, Database.java, AuthService.java,
ReportService.java, UserAccount.java, Employee.java, Schedule.java,
WorkLog.java, TimeOffRequest.java

How to run (recommended - Maven):
1. In Eclipse: File -> Import -> Maven -> Existing Maven Projects, select the repository root, then run Main.java.
2. In a terminal at the repository root:
   mvn clean package
   java -jar target/employee-time-management.jar
   (or: mvn compile exec:java)
3. Optional terminal mode:
   java -jar target/employee-time-management.jar --cli

Initial accounts (seeded on first run):
- HR Manager: username "hr", initial password "12345" (prompted to change on first login)
- Employees: username from full name (e.g. "john.smith"), initial password "welcome123"

Data storage:
Data is persisted in SQLite (employee_time.db) in the working directory.
If employee_time_data.ser exists on first run, its records are imported automatically.
