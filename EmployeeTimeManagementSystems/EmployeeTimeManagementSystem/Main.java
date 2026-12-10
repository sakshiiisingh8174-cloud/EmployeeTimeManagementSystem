import java.awt.GraphicsEnvironment;
import java.io.Console;
import java.nio.file.Path;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Scanner;
import java.util.Set;
import javax.swing.SwingUtilities;

/** Employee Time Management System - Swing GUI and optional CLI (--cli). */
public class Main {
    private static final DataStore store = new DataStore();
    private static Scanner in;

    public static void main(String[] args) {
        store.load();

        boolean forceCli = false;
        for (String arg : args) {
            if ("--cli".equalsIgnoreCase(arg)) {
                forceCli = true;
                break;
            }
        }

        if (forceCli || GraphicsEnvironment.isHeadless()) {
            runCli();
            return;
        }

        SwingUtilities.invokeLater(() -> {
            UiTheme.applyGlobalDefaults();
            AppFrame frame = new AppFrame(store);
            frame.setVisible(true);
            if (store.wasMigratedFromLegacy()) {
                UiTheme.showInfo(frame, "Data Migrated",
                        "Existing records from employee_time_data.ser were migrated to SQLite (employee_time.db).");
            }
        });
    }

    // ------------------------------------------------------------------ CLI

    private static void runCli() {
        in = new Scanner(System.in);
        System.out.println("=== Employee Time Management System (CLI) ===");
        if (store.wasMigratedFromLegacy()) {
            System.out.println("[Migrated legacy employee_time_data.ser into employee_time.db]");
        }
        while (true) {
            System.out.println("\n1. Sign In");
            System.out.println("2. Exit");
            int choice = readInt("Choose: ");
            switch (choice) {
                case 1 -> signInCli();
                case 2 -> {
                    System.out.println("Goodbye!");
                    return;
                }
                default -> System.out.println("Invalid choice.");
            }
        }
    }

    private static void signInCli() {
        String username = readLine("Username: ").trim();
        char[] pw = readPassword("Password: ");
        Database.AuthResult auth;
        try {
            auth = store.authenticate(username, pw);
        } finally {
            Arrays.fill(pw, '\0');
        }
        if (auth.outcome != Database.AuthResult.Outcome.SUCCESS) {
            System.out.println(auth.message);
            return;
        }
        UserAccount user = auth.user;
        if (user.isMustChangePassword()) {
            System.out.println("You are using a temporary password. Please update it now.");
            changePasswordCli(user);
        }
        if (user.getRole() == UserAccount.Role.HR) {
            hrMenu(user);
        } else {
            Employee emp = user.getEmployeeId() == null ? null : store.findEmployee(user.getEmployeeId());
            if (emp == null) {
                System.out.println("No employee record linked to this account.");
                return;
            }
            employeeMenu(user, emp);
        }
    }

    private static void changePasswordCli(UserAccount user) {
        char[] cur = readPassword("Current password: ");
        char[] next = readPassword("New password (min 6 chars): ");
        char[] conf = readPassword("Confirm new password: ");
        try {
            if (!Arrays.equals(next, conf)) {
                System.out.println("Passwords do not match.");
                return;
            }
            String err = store.changePassword(user.getId(), cur, next);
            System.out.println(err == null ? "Password updated." : err);
        } finally {
            Arrays.fill(cur, '\0');
            Arrays.fill(next, '\0');
            Arrays.fill(conf, '\0');
        }
    }

    // ------------------------------------------------------------------ HR

    private static void hrMenu(UserAccount user) {
        while (true) {
            System.out.println("\n--- HR Manager Dashboard (" + user.getUsername() + ") ---");
            System.out.println("1. Time Off Management");
            System.out.println("2. Schedule Management");
            System.out.println("3. Time Tracking Review");
            System.out.println("4. Generate & Export Reports");
            System.out.println("5. Add Employee");
            System.out.println("6. Change Password");
            System.out.println("7. Logout");
            switch (readInt("Choose: ")) {
                case 1 -> timeOffManagement(user);
                case 2 -> scheduleManagement();
                case 3 -> timeTrackingReview();
                case 4 -> generateReportCli(null);
                case 5 -> addEmployee();
                case 6 -> changePasswordCli(user);
                case 7 -> { return; }
                default -> System.out.println("Invalid choice.");
            }
        }
    }

    private static void timeOffManagement(UserAccount user) {
        System.out.println("\n--- Time Off Requests ---");
        store.refresh();
        if (store.requests.isEmpty()) {
            System.out.println("No time off requests.");
            return;
        }
        printRequests(store.requests);
        int id = readInt("Enter request ID to review (0 to go back): ");
        if (id == 0) return;
        TimeOffRequest req = null;
        for (TimeOffRequest r : store.requests) if (r.getId() == id) req = r;
        if (req == null) { System.out.println("Request not found."); return; }
        if (req.getStatus() != TimeOffRequest.Status.PENDING) {
            System.out.println("This request has already been " + req.getStatus() + ".");
            return;
        }
        String d = readLine("Approve or Deny? (A/D): ").trim().toUpperCase();
        if (d.startsWith("A")) store.reviewTimeOffRequest(req.getId(), TimeOffRequest.Status.APPROVED, user.getUsername());
        else if (d.startsWith("D")) store.reviewTimeOffRequest(req.getId(), TimeOffRequest.Status.DENIED, user.getUsername());
        else { System.out.println("No change made."); return; }
        System.out.println("Request #" + req.getId() + " updated.");
    }

    private static void scheduleManagement() {
        System.out.println("\n--- Employee Schedules ---");
        store.refresh();
        System.out.printf("%-4s %-15s %-13s %s%n", "ID", "Name", "Shift", "Days Off");
        for (Schedule s : store.schedules) {
            System.out.printf("%-4d %-15s %-13s %s%n", s.getEmpId(), store.nameOf(s.getEmpId()),
                    s.getShiftStart() + "-" + s.getShiftEnd(), s.daysOffText());
        }
        int id = readInt("Enter employee ID to update (0 to go back): ");
        if (id == 0) return;
        if (store.findSchedule(id) == null) { System.out.println("Employee not found."); return; }
        LocalTime start = readTime("Shift start (HH:mm): ");
        LocalTime end = readTime("Shift end (HH:mm): ");
        if (!end.isAfter(start)) { System.out.println("Shift end must be after shift start."); return; }
        Set<DayOfWeek> off = readDaysOff();
        store.updateSchedule(id, start, end, off);
        System.out.println("Schedule updated for " + store.nameOf(id) + ".");
    }

    private static void timeTrackingReview() {
        System.out.println("\n--- Time Logs ---");
        store.refresh();
        if (store.logs.isEmpty()) { System.out.println("No work hours have been logged yet."); return; }
        System.out.printf("%-4s %-15s %-12s %-6s %-6s %s%n", "ID", "Employee", "Date", "In", "Out", "Hours");
        for (WorkLog w : store.logs) {
            System.out.printf("%-4d %-15s %-12s %-6s %-6s %.2f%n", w.getId(), store.nameOf(w.getEmpId()),
                    w.getDate(), w.getStart(), w.getEnd(), w.hours());
        }
        int logId = readInt("Enter log ID to correct (0 to go back): ");
        if (logId == 0) return;
        LocalTime start = readTime("Corrected start time (HH:mm): ");
        LocalTime end = readTime("Corrected end time (HH:mm): ");
        if (!end.isAfter(start)) { System.out.println("End time must be after start time."); return; }
        String notes = readLine("Notes (optional): ");
        store.updateWorkLog(logId, start, end, notes);
        System.out.println("Log #" + logId + " corrected.");
    }

    private static void generateReportCli(Employee lockedEmployee) {
        System.out.println("\n--- Generate Report ---");
        int empId = lockedEmployee != null ? lockedEmployee.getId()
                : readInt("Employee ID (0 for all employees): ");
        LocalDate from = readDate("From date (yyyy-MM-dd): ", LocalDate.now().withDayOfMonth(1));
        LocalDate to = readDate("To date (yyyy-MM-dd): ", LocalDate.now());
        try {
            ReportService.ReportData data = ReportService.build(store, empId, from, to);
            System.out.println("\n" + ReportService.formatText(data));
            String fmt = readLine("Export? (csv / html / json / txt / Enter to skip): ").trim().toLowerCase();
            if (fmt.isEmpty()) return;
            Path out = Path.of("time-report-" + from + "-to-" + to + "." + fmt);
            switch (fmt) {
                case "csv" -> ReportService.exportCsv(data, out);
                case "html" -> ReportService.exportHtml(data, out);
                case "json" -> ReportService.exportJson(data, out);
                case "txt" -> ReportService.exportText(data, out);
                default -> { System.out.println("Unknown format."); return; }
            }
            System.out.println("Exported to " + out.toAbsolutePath());
        } catch (Exception ex) {
            System.out.println("Report error: " + ex.getMessage());
        }
    }

    private static void addEmployee() {
        String name = readLine("New employee name: ").trim();
        String dept = readLine("Department (Enter for General): ").trim();
        String title = readLine("Role title (Enter for Staff): ").trim();
        String username = readLine("Login username (Enter for auto): ").trim();
        char[] pw = readPassword("Initial password (min 6 chars): ");
        try {
            Employee e = store.addEmployee(name, dept, title, username, pw);
            UserAccount ua = store.findUserByEmployeeId(e.getId());
            System.out.println("Employee added: " + e.getName() + " (ID " + e.getId()
                    + ", username: " + (ua == null ? "-" : ua.getUsername()) + ").");
        } catch (Exception ex) {
            System.out.println("Could not add employee: " + ex.getMessage());
        } finally {
            Arrays.fill(pw, '\0');
        }
    }

    // ------------------------------------------------------------ Employee

    private static void employeeMenu(UserAccount user, Employee emp) {
        System.out.println("Welcome, " + emp.getName() + "!");
        while (true) {
            System.out.println("\n--- Employee Dashboard ---");
            System.out.println("1. Log Work Hours");
            System.out.println("2. Request Time Off");
            System.out.println("3. My Time Off Requests");
            System.out.println("4. View Schedule");
            System.out.println("5. My Reports & Export");
            System.out.println("6. Change Password");
            System.out.println("7. Logout");
            switch (readInt("Choose: ")) {
                case 1 -> logWorkHours(emp);
                case 2 -> requestTimeOff(emp);
                case 3 -> myRequests(emp);
                case 4 -> viewSchedule(emp);
                case 5 -> generateReportCli(emp);
                case 6 -> changePasswordCli(user);
                case 7 -> { return; }
                default -> System.out.println("Invalid choice.");
            }
        }
    }

    private static void logWorkHours(Employee emp) {
        LocalDate date = readDate("Date (yyyy-MM-dd, Enter for today): ", LocalDate.now());
        LocalTime start = readTime("Start time (HH:mm): ");
        LocalTime end = readTime("End time (HH:mm): ");
        String notes = readLine("Notes (optional): ");
        try {
            WorkLog w = store.addWorkLog(emp.getId(), date, start, end, notes);
            System.out.printf("Work hours logged: %.2f hours on %s.%n", w.hours(), date);
        } catch (Exception ex) {
            System.out.println(ex.getMessage());
        }
    }

    private static void requestTimeOff(Employee emp) {
        LocalDate from = readDate("From date (yyyy-MM-dd): ", null);
        LocalDate to = readDate("To date (yyyy-MM-dd): ", null);
        String reason = readLine("Reason: ").trim();
        try {
            TimeOffRequest r = store.addTimeOffRequest(emp.getId(), from, to, reason);
            System.out.println("Time off request #" + r.getId() + " submitted (" + r.days() + " day(s)).");
        } catch (Exception ex) {
            System.out.println(ex.getMessage());
        }
    }

    private static void myRequests(Employee emp) {
        store.refresh();
        List<TimeOffRequest> mine = new ArrayList<>();
        for (TimeOffRequest r : store.requests) if (r.getEmpId() == emp.getId()) mine.add(r);
        if (mine.isEmpty()) { System.out.println("You have no time off requests."); return; }
        printRequests(mine);
    }

    private static void viewSchedule(Employee emp) {
        Schedule s = store.findSchedule(emp.getId());
        if (s == null) { System.out.println("No schedule set for you yet."); return; }
        LocalDate from = readDate("From date (yyyy-MM-dd, Enter for today): ", LocalDate.now());
        LocalDate to = readDate("To date (yyyy-MM-dd, Enter for 6 days later): ", from.plusDays(6));
        if (to.isBefore(from)) { System.out.println("'To' date cannot be before 'From' date."); return; }
        if (to.isAfter(from.plusDays(90))) { System.out.println("Please choose a range of at most 90 days."); return; }
        System.out.println("\nSchedule for " + emp.getName());
        System.out.printf("%-12s %-10s %s%n", "Date", "Day", "Work Schedule");
        for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1)) {
            String info;
            if (isOnApprovedTimeOff(emp.getId(), d)) info = "Approved time off";
            else if (s.getDaysOff().contains(d.getDayOfWeek())) info = "Day off";
            else info = s.getShiftStart() + " - " + s.getShiftEnd();
            System.out.printf("%-12s %-10s %s%n", d, d.getDayOfWeek().toString().substring(0, 3), info);
        }
    }

    private static boolean isOnApprovedTimeOff(int empId, LocalDate d) {
        for (TimeOffRequest r : store.requests) {
            if (r.getEmpId() == empId && r.getStatus() == TimeOffRequest.Status.APPROVED && r.covers(d)) return true;
        }
        return false;
    }

    // ------------------------------------------------------------- Helpers

    private static void printRequests(List<TimeOffRequest> list) {
        System.out.printf("%-4s %-15s %-12s %-12s %-5s %-9s %s%n",
                "ID", "Employee", "From", "To", "Days", "Status", "Reason");
        for (TimeOffRequest r : list) {
            System.out.printf("%-4d %-15s %-12s %-12s %-5d %-9s %s%n",
                    r.getId(), store.nameOf(r.getEmpId()), r.getFrom(), r.getTo(),
                    r.days(), r.getStatus(), r.getReason());
        }
    }

    private static Set<DayOfWeek> readDaysOff() {
        while (true) {
            String line = readLine("Days off (e.g. SAT,SUN or 'none'): ").trim().toUpperCase();
            if (line.equals("NONE") || line.isEmpty()) return EnumSet.noneOf(DayOfWeek.class);
            Set<DayOfWeek> parsed = Schedule.parseDaysOff(line);
            if (!parsed.isEmpty()) return parsed;
            System.out.println("Could not understand that. Use day names like MON,TUE or SAT,SUN.");
        }
    }

    private static char[] readPassword(String prompt) {
        Console console = System.console();
        if (console != null) {
            char[] pw = console.readPassword("%s", prompt);
            return pw == null ? new char[0] : pw;
        }
        return readLine(prompt).toCharArray();
    }

    private static String readLine(String prompt) {
        System.out.print(prompt);
        if (!in.hasNextLine()) {
            System.out.println("\n(input closed)");
            System.exit(0);
        }
        return in.nextLine();
    }

    private static int readInt(String prompt) {
        while (true) {
            String s = readLine(prompt).trim();
            try { return Integer.parseInt(s); }
            catch (NumberFormatException e) { System.out.println("Please enter a number."); }
        }
    }

    private static LocalDate readDate(String prompt, LocalDate defaultValue) {
        while (true) {
            String s = readLine(prompt).trim();
            if (s.isEmpty() && defaultValue != null) return defaultValue;
            try { return LocalDate.parse(s); }
            catch (DateTimeParseException e) { System.out.println("Invalid date. Use yyyy-MM-dd."); }
        }
    }

    private static LocalTime readTime(String prompt) {
        while (true) {
            String s = readLine(prompt).trim();
            try { return LocalTime.parse(s); }
            catch (DateTimeParseException e) { System.out.println("Invalid time. Use 24-hour HH:mm."); }
        }
    }
}
