import java.io.File;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Application data facade backed by SQLite (via Database).
 * Keeps legacy Serializable field names so existing employee_time_data.ser
 * files can be read directly during first-time migration.
 */
class DataStore implements java.io.Serializable {
    private static final long serialVersionUID = 1L;
    private static final String LEGACY_DATA_FILE = "employee_time_data.ser";

    List<Employee> employees = new ArrayList<>();
    List<Schedule> schedules = new ArrayList<>();
    List<WorkLog> logs = new ArrayList<>();
    List<TimeOffRequest> requests = new ArrayList<>();
    private int nextEmployeeId = 1;
    private int nextRequestId = 1;

    private transient Database db;

    DataStore() {
        this(Database.DEFAULT_DB_FILE);
    }

    DataStore(String dbPath) {
        this.db = new Database(dbPath);
    }

    private Database database() {
        if (db == null) {
            db = new Database(Database.DEFAULT_DB_FILE);
        }
        return db;
    }

    void load() {
        database().initialize(new File(LEGACY_DATA_FILE));
        refresh();
    }

    void refresh() {
        employees = database().listEmployees();
        schedules = database().listSchedules();
        logs = database().listWorkLogs();
        requests = database().listTimeOffRequests();
    }

    void save() {
        // SQLite persists every mutation immediately inside transactions.
    }

    boolean wasMigratedFromLegacy() {
        return database().wasMigratedFromLegacy();
    }

    Database.AuthResult authenticate(String username, char[] password) {
        return database().authenticate(username, password);
    }

    String changePassword(int userId, char[] currentPassword, char[] newPassword) {
        return database().changePassword(userId, currentPassword, newPassword);
    }

    String resetPassword(int userId, char[] newPassword, boolean mustChange) {
        return database().resetPassword(userId, newPassword, mustChange);
    }

    UserAccount findUserByEmployeeId(int empId) {
        return database().findUserByEmployeeId(empId);
    }

    List<UserAccount> listUsers() {
        return database().listUsers();
    }

    Employee addEmployee(String name, String department, String roleTitle, String username, char[] initialPassword) {
        Employee e = database().addEmployee(name, department, roleTitle, username, initialPassword);
        refresh();
        return e;
    }

    void updateEmployee(int id, String name, String department, String roleTitle) {
        database().updateEmployee(id, name, department, roleTitle);
        refresh();
    }

    void deleteEmployee(int id) {
        database().deleteEmployee(id);
        refresh();
    }

    void updateSchedule(int empId, LocalTime start, LocalTime end, Set<DayOfWeek> daysOff) {
        database().updateSchedule(empId, start, end, daysOff);
        refresh();
    }

    WorkLog addWorkLog(int empId, LocalDate date, LocalTime start, LocalTime end, String notes) {
        WorkLog w = database().addWorkLog(empId, date, start, end, notes);
        refresh();
        return w;
    }

    void updateWorkLog(int logId, LocalTime start, LocalTime end, String notes) {
        database().updateWorkLog(logId, start, end, notes);
        refresh();
    }

    void deleteWorkLog(int logId) {
        database().deleteWorkLog(logId);
        refresh();
    }

    TimeOffRequest addTimeOffRequest(int empId, LocalDate from, LocalDate to, String reason) {
        TimeOffRequest r = database().addTimeOffRequest(empId, from, to, reason);
        refresh();
        return r;
    }

    void reviewTimeOffRequest(int reqId, TimeOffRequest.Status status, String reviewedBy) {
        database().reviewTimeOffRequest(reqId, status, reviewedBy);
        refresh();
    }

    Employee findEmployee(int id) {
        for (Employee e : employees) if (e.getId() == id) return e;
        return null;
    }

    Employee findEmployeeByName(String name) {
        if (name == null) return null;
        String target = name.trim();
        for (Employee e : employees) if (e.getName().equalsIgnoreCase(target)) return e;
        return null;
    }

    Schedule findSchedule(int id) {
        for (Schedule s : schedules) if (s.getEmpId() == id) return s;
        return null;
    }

    String nameOf(int id) {
        Employee e = findEmployee(id);
        return e == null ? "Unknown" : e.getName();
    }
}
