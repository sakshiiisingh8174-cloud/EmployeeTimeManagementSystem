import java.io.File;
import java.io.FileInputStream;
import java.io.ObjectInputStream;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * SQLite persistence layer backed by JDBC with transactional integrity,
 * schema initialization, and one-time migration from legacy .ser files.
 */
class Database {
    static final String DEFAULT_DB_FILE = "employee_time.db";

    static class AuthResult {
        enum Outcome { SUCCESS, INVALID_CREDENTIALS, LOCKED }

        final Outcome outcome;
        final UserAccount user;
        final String message;

        private AuthResult(Outcome outcome, UserAccount user, String message) {
            this.outcome = outcome;
            this.user = user;
            this.message = message;
        }

        static AuthResult success(UserAccount user) {
            return new AuthResult(Outcome.SUCCESS, user, "Authenticated.");
        }

        static AuthResult failure(Outcome outcome, String message) {
            return new AuthResult(outcome, null, message);
        }
    }

    private final String jdbcUrl;
    private boolean migratedFromLegacy;

    Database() {
        this(DEFAULT_DB_FILE);
    }

    Database(String dbFilePath) {
        this.jdbcUrl = "jdbc:sqlite:" + dbFilePath;
    }

    boolean wasMigratedFromLegacy() {
        return migratedFromLegacy;
    }

    Connection connect() throws SQLException {
        Connection conn = DriverManager.getConnection(jdbcUrl);
        try (Statement st = conn.createStatement()) {
            st.execute("PRAGMA foreign_keys = ON");
            st.execute("PRAGMA busy_timeout = 5000");
        }
        return conn;
    }

    void initialize(File legacySerFile) {
        try (Connection conn = connect()) {
            try (Statement st = conn.createStatement()) {
                st.execute("PRAGMA journal_mode = WAL");
                st.execute("""
                    CREATE TABLE IF NOT EXISTS employees (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        name TEXT NOT NULL UNIQUE COLLATE NOCASE,
                        department TEXT NOT NULL DEFAULT 'General',
                        role_title TEXT NOT NULL DEFAULT 'Staff',
                        created_at TEXT NOT NULL
                    )
                    """);
                st.execute("""
                    CREATE TABLE IF NOT EXISTS users (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        username TEXT NOT NULL UNIQUE COLLATE NOCASE,
                        password_hash TEXT NOT NULL,
                        role TEXT NOT NULL CHECK (role IN ('HR', 'EMPLOYEE')),
                        employee_id INTEGER UNIQUE REFERENCES employees(id) ON DELETE CASCADE,
                        must_change_password INTEGER NOT NULL DEFAULT 0,
                        failed_attempts INTEGER NOT NULL DEFAULT 0,
                        locked_until TEXT,
                        created_at TEXT NOT NULL
                    )
                    """);
                st.execute("""
                    CREATE TABLE IF NOT EXISTS schedules (
                        emp_id INTEGER PRIMARY KEY REFERENCES employees(id) ON DELETE CASCADE,
                        shift_start TEXT NOT NULL,
                        shift_end TEXT NOT NULL,
                        days_off TEXT NOT NULL
                    )
                    """);
                st.execute("""
                    CREATE TABLE IF NOT EXISTS work_logs (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        emp_id INTEGER NOT NULL REFERENCES employees(id) ON DELETE CASCADE,
                        work_date TEXT NOT NULL,
                        start_time TEXT NOT NULL,
                        end_time TEXT NOT NULL,
                        notes TEXT NOT NULL DEFAULT '',
                        created_at TEXT NOT NULL
                    )
                    """);
                st.execute("""
                    CREATE TABLE IF NOT EXISTS time_off_requests (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        emp_id INTEGER NOT NULL REFERENCES employees(id) ON DELETE CASCADE,
                        from_date TEXT NOT NULL,
                        to_date TEXT NOT NULL,
                        reason TEXT NOT NULL,
                        status TEXT NOT NULL CHECK (status IN ('PENDING', 'APPROVED', 'DENIED')),
                        reviewed_by TEXT,
                        reviewed_at TEXT,
                        created_at TEXT NOT NULL
                    )
                    """);
                st.execute("CREATE INDEX IF NOT EXISTS idx_work_logs_emp_date ON work_logs(emp_id, work_date)");
                st.execute("CREATE INDEX IF NOT EXISTS idx_requests_emp_status ON time_off_requests(emp_id, status)");
            }

            if (countRows(conn, "employees") == 0 && legacySerFile != null && legacySerFile.exists()) {
                migratedFromLegacy = migrateLegacySer(conn, legacySerFile);
            }
            seedDefaultsIfNeeded(conn);
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to initialize database: " + e.getMessage(), e);
        }
    }

    private int countRows(Connection conn, String table) throws SQLException {
        try (Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM " + table)) {
            return rs.next() ? rs.getInt(1) : 0;
        }
    }

    private boolean migrateLegacySer(Connection conn, File serFile) {
        DataStore legacy;
        try (ObjectInputStream in = new ObjectInputStream(new FileInputStream(serFile))) {
            legacy = (DataStore) in.readObject();
        } catch (Exception ex) {
            System.err.println("Legacy .ser migration skipped (" + ex.getMessage() + ").");
            return false;
        }

        String now = Instant.now().toString();
        try {
            conn.setAutoCommit(false);
            try (PreparedStatement empPs = conn.prepareStatement(
                    "INSERT INTO employees(id, name, department, role_title, created_at) VALUES(?,?,?,?,?)");
                 PreparedStatement userPs = conn.prepareStatement(
                    "INSERT INTO users(username, password_hash, role, employee_id, must_change_password, created_at) VALUES(?,?,?,?,1,?)");
                 PreparedStatement schPs = conn.prepareStatement(
                    "INSERT INTO schedules(emp_id, shift_start, shift_end, days_off) VALUES(?,?,?,?)");
                 PreparedStatement logPs = conn.prepareStatement(
                    "INSERT INTO work_logs(emp_id, work_date, start_time, end_time, notes, created_at) VALUES(?,?,?,?,?,?)");
                 PreparedStatement reqPs = conn.prepareStatement(
                    "INSERT INTO time_off_requests(id, emp_id, from_date, to_date, reason, status, created_at) VALUES(?,?,?,?,?,?,?)")) {

                String defaultEmpHash = AuthService.hashPassword("welcome123".toCharArray());
                for (Employee e : legacy.employees) {
                    empPs.setInt(1, e.getId());
                    empPs.setString(2, e.getName());
                    empPs.setString(3, e.getDepartment());
                    empPs.setString(4, e.getRoleTitle());
                    empPs.setString(5, now);
                    empPs.executeUpdate();

                    String username = uniqueUsername(conn, AuthService.suggestUsername(e.getName()));
                    userPs.setString(1, username);
                    userPs.setString(2, defaultEmpHash);
                    userPs.setString(3, UserAccount.Role.EMPLOYEE.name());
                    userPs.setInt(4, e.getId());
                    userPs.setString(5, now);
                    userPs.executeUpdate();
                }

                for (Schedule s : legacy.schedules) {
                    schPs.setInt(1, s.getEmpId());
                    schPs.setString(2, s.getShiftStart().toString());
                    schPs.setString(3, s.getShiftEnd().toString());
                    schPs.setString(4, s.daysOffStorage());
                    schPs.executeUpdate();
                }

                for (WorkLog w : legacy.logs) {
                    logPs.setInt(1, w.getEmpId());
                    logPs.setString(2, w.getDate().toString());
                    logPs.setString(3, w.getStart().toString());
                    logPs.setString(4, w.getEnd().toString());
                    logPs.setString(5, w.getNotes());
                    logPs.setString(6, now);
                    logPs.executeUpdate();
                }

                for (TimeOffRequest r : legacy.requests) {
                    reqPs.setInt(1, r.getId());
                    reqPs.setInt(2, r.getEmpId());
                    reqPs.setString(3, r.getFrom().toString());
                    reqPs.setString(4, r.getTo().toString());
                    reqPs.setString(5, r.getReason());
                    reqPs.setString(6, r.getStatus().name());
                    reqPs.setString(7, now);
                    reqPs.executeUpdate();
                }
            }
            conn.commit();
            return true;
        } catch (SQLException ex) {
            try { conn.rollback(); } catch (SQLException ignored) {}
            throw new IllegalStateException("Failed migrating legacy data: " + ex.getMessage(), ex);
        } finally {
            try { conn.setAutoCommit(true); } catch (SQLException ignored) {}
        }
    }

    private void seedDefaultsIfNeeded(Connection conn) throws SQLException {
        String now = Instant.now().toString();
        if (countRows(conn, "employees") == 0) {
            insertEmployeeWithDefaults(conn, "John Smith", "Operations", "Specialist",
                    "john.smith", "welcome123".toCharArray(), true);
            insertEmployeeWithDefaults(conn, "Emily Davis", "Engineering", "Developer",
                    "emily.davis", "welcome123".toCharArray(), true);
        }
        try (PreparedStatement check = conn.prepareStatement("SELECT COUNT(*) FROM users WHERE role = 'HR'");
             ResultSet rs = check.executeQuery()) {
            if (rs.next() && rs.getInt(1) == 0) {
                try (PreparedStatement ins = conn.prepareStatement(
                        "INSERT INTO users(username, password_hash, role, employee_id, must_change_password, created_at) VALUES(?,?,?,NULL,1,?)")) {
                    ins.setString(1, "hr");
                    ins.setString(2, AuthService.hashPassword("12345".toCharArray()));
                    ins.setString(3, UserAccount.Role.HR.name());
                    ins.setString(4, now);
                    ins.executeUpdate();
                }
            }
        }
    }

    private String uniqueUsername(Connection conn, String base) throws SQLException {
        String candidate = base;
        int suffix = 2;
        while (usernameExists(conn, candidate)) {
            candidate = base + suffix++;
        }
        return candidate;
    }

    private boolean usernameExists(Connection conn, String username) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("SELECT 1 FROM users WHERE username = ?")) {
            ps.setString(1, username);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    // ------------------------------------------------------------------ Auth

    AuthResult authenticate(String username, char[] password) {
        if (username == null || username.isBlank() || password == null || password.length == 0) {
            return AuthResult.failure(AuthResult.Outcome.INVALID_CREDENTIALS, "Username and password are required.");
        }
        String cleanUser = username.trim();
        try (Connection conn = connect();
             PreparedStatement ps = conn.prepareStatement(
                     "SELECT id, username, password_hash, role, employee_id, must_change_password, failed_attempts, locked_until FROM users WHERE username = ?")) {
            ps.setString(1, cleanUser);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return AuthResult.failure(AuthResult.Outcome.INVALID_CREDENTIALS, "Invalid username or password.");
                }
                int userId = rs.getInt("id");
                String dbUser = rs.getString("username");
                String storedHash = rs.getString("password_hash");
                UserAccount.Role role = UserAccount.Role.valueOf(rs.getString("role"));
                int empIdVal = rs.getInt("employee_id");
                Integer empId = rs.wasNull() ? null : empIdVal;
                boolean mustChange = rs.getInt("must_change_password") == 1;
                int failed = rs.getInt("failed_attempts");
                String lockedStr = rs.getString("locked_until");
                Instant lockedUntil = lockedStr == null ? null : Instant.parse(lockedStr);

                Instant now = Instant.now();
                if (lockedUntil != null && lockedUntil.isAfter(now)) {
                    long secs = Math.max(1, java.time.Duration.between(now, lockedUntil).getSeconds());
                    return AuthResult.failure(AuthResult.Outcome.LOCKED,
                            "Account temporarily locked. Try again in " + secs + "s.");
                }

                if (!AuthService.verifyPassword(password, storedHash)) {
                    int nextFailed = failed + 1;
                    Instant nextLock = null;
                    String msg;
                    if (nextFailed >= AuthService.MAX_FAILED_ATTEMPTS) {
                        nextLock = now.plusSeconds(AuthService.LOCKOUT_SECONDS);
                        nextFailed = 0;
                        msg = "Too many failed attempts. Account locked for " + AuthService.LOCKOUT_SECONDS + "s.";
                    } else {
                        int remaining = AuthService.MAX_FAILED_ATTEMPTS - nextFailed;
                        msg = "Invalid username or password (" + remaining + " attempt(s) left).";
                    }
                    try (PreparedStatement upd = conn.prepareStatement(
                            "UPDATE users SET failed_attempts = ?, locked_until = ? WHERE id = ?")) {
                        upd.setInt(1, nextFailed);
                        if (nextLock == null) upd.setNull(2, Types.VARCHAR);
                        else upd.setString(2, nextLock.toString());
                        upd.setInt(3, userId);
                        upd.executeUpdate();
                    }
                    return AuthResult.failure(
                            nextLock != null ? AuthResult.Outcome.LOCKED : AuthResult.Outcome.INVALID_CREDENTIALS,
                            msg);
                }

                try (PreparedStatement upd = conn.prepareStatement(
                        "UPDATE users SET failed_attempts = 0, locked_until = NULL WHERE id = ?")) {
                    upd.setInt(1, userId);
                    upd.executeUpdate();
                }
                return AuthResult.success(new UserAccount(userId, dbUser, role, empId, mustChange, 0, null));
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Authentication failed: " + e.getMessage(), e);
        }
    }

    String changePassword(int userId, char[] currentPassword, char[] newPassword) {
        String policyError = AuthService.validateNewPassword(newPassword);
        if (policyError != null) return policyError;

        try (Connection conn = connect();
             PreparedStatement ps = conn.prepareStatement("SELECT password_hash FROM users WHERE id = ?")) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return "User account not found.";
                if (!AuthService.verifyPassword(currentPassword, rs.getString("password_hash"))) {
                    return "Current password is incorrect.";
                }
            }
            String nextHash = AuthService.hashPassword(newPassword);
            try (PreparedStatement upd = conn.prepareStatement(
                    "UPDATE users SET password_hash = ?, must_change_password = 0 WHERE id = ?")) {
                upd.setString(1, nextHash);
                upd.setInt(2, userId);
                upd.executeUpdate();
            }
            return null;
        } catch (SQLException e) {
            return "Could not update password: " + e.getMessage();
        }
    }

    String resetPassword(int userId, char[] newPassword, boolean mustChange) {
        String policyError = AuthService.validateNewPassword(newPassword);
        if (policyError != null) return policyError;

        String nextHash = AuthService.hashPassword(newPassword);
        try (Connection conn = connect();
             PreparedStatement upd = conn.prepareStatement(
                     "UPDATE users SET password_hash = ?, must_change_password = ?, failed_attempts = 0, locked_until = NULL WHERE id = ?")) {
            upd.setString(1, nextHash);
            upd.setInt(2, mustChange ? 1 : 0);
            upd.setInt(3, userId);
            if (upd.executeUpdate() == 0) return "User account not found.";
            return null;
        } catch (SQLException e) {
            return "Could not reset password: " + e.getMessage();
        }
    }

    UserAccount findUserByEmployeeId(int empId) {
        try (Connection conn = connect();
             PreparedStatement ps = conn.prepareStatement(
                     "SELECT id, username, role, employee_id, must_change_password, failed_attempts, locked_until FROM users WHERE employee_id = ?")) {
            ps.setInt(1, empId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapUser(rs) : null;
            }
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    List<UserAccount> listUsers() {
        List<UserAccount> list = new ArrayList<>();
        try (Connection conn = connect();
             Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery(
                     "SELECT id, username, role, employee_id, must_change_password, failed_attempts, locked_until FROM users ORDER BY id")) {
            while (rs.next()) list.add(mapUser(rs));
            return list;
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    private UserAccount mapUser(ResultSet rs) throws SQLException {
        int empVal = rs.getInt("employee_id");
        Integer empId = rs.wasNull() ? null : empVal;
        String locked = rs.getString("locked_until");
        return new UserAccount(
                rs.getInt("id"),
                rs.getString("username"),
                UserAccount.Role.valueOf(rs.getString("role")),
                empId,
                rs.getInt("must_change_password") == 1,
                rs.getInt("failed_attempts"),
                locked == null ? null : Instant.parse(locked)
        );
    }

    // -------------------------------------------------------------- Employees

    List<Employee> listEmployees() {
        List<Employee> list = new ArrayList<>();
        try (Connection conn = connect();
             Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("SELECT id, name, department, role_title FROM employees ORDER BY id")) {
            while (rs.next()) {
                list.add(new Employee(
                        rs.getInt("id"),
                        rs.getString("name"),
                        rs.getString("department"),
                        rs.getString("role_title")));
            }
            return list;
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    Employee addEmployee(String name, String department, String roleTitle, String username, char[] initialPassword) {
        String cleanName = name == null ? "" : name.trim();
        if (cleanName.isEmpty()) throw new IllegalArgumentException("Employee name cannot be empty.");
        String cleanUser = (username == null || username.isBlank())
                ? AuthService.suggestUsername(cleanName)
                : username.trim();
        String pwErr = AuthService.validateNewPassword(initialPassword);
        if (pwErr != null) throw new IllegalArgumentException(pwErr);

        try (Connection conn = connect()) {
            return insertEmployeeWithDefaults(conn, cleanName, department, roleTitle, cleanUser, initialPassword, true);
        } catch (SQLException e) {
            String msg = e.getMessage() == null ? "" : e.getMessage();
            if (msg.contains("UNIQUE") || msg.contains("constraint")) {
                throw new IllegalArgumentException("Employee name or username already exists.");
            }
            throw new IllegalStateException("Could not add employee: " + msg, e);
        }
    }

    private Employee insertEmployeeWithDefaults(Connection conn, String name, String department, String roleTitle,
                                                String username, char[] initialPassword, boolean mustChange) throws SQLException {
        String dept = (department == null || department.isBlank()) ? "General" : department.trim();
        String title = (roleTitle == null || roleTitle.isBlank()) ? "Staff" : roleTitle.trim();
        String now = Instant.now().toString();
        String hash = AuthService.hashPassword(initialPassword);

        boolean prevAuto = conn.getAutoCommit();
        conn.setAutoCommit(false);
        try {
            int empId;
            try (PreparedStatement ps = conn.prepareStatement(
                    "INSERT INTO employees(name, department, role_title, created_at) VALUES(?,?,?,?)",
                    Statement.RETURN_GENERATED_KEYS)) {
                ps.setString(1, name);
                ps.setString(2, dept);
                ps.setString(3, title);
                ps.setString(4, now);
                ps.executeUpdate();
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (!keys.next()) throw new SQLException("Failed to read new employee ID.");
                    empId = keys.getInt(1);
                }
            }

            try (PreparedStatement ps = conn.prepareStatement(
                    "INSERT INTO schedules(emp_id, shift_start, shift_end, days_off) VALUES(?,?,?,?)")) {
                ps.setInt(1, empId);
                ps.setString(2, "09:00");
                ps.setString(3, "17:00");
                ps.setString(4, "SATURDAY,SUNDAY");
                ps.executeUpdate();
            }

            try (PreparedStatement ps = conn.prepareStatement(
                    "INSERT INTO users(username, password_hash, role, employee_id, must_change_password, created_at) VALUES(?,?,?,?,?,?)")) {
                ps.setString(1, username);
                ps.setString(2, hash);
                ps.setString(3, UserAccount.Role.EMPLOYEE.name());
                ps.setInt(4, empId);
                ps.setInt(5, mustChange ? 1 : 0);
                ps.setString(6, now);
                ps.executeUpdate();
            }

            conn.commit();
            return new Employee(empId, name, dept, title);
        } catch (SQLException ex) {
            try { conn.rollback(); } catch (SQLException ignored) {}
            throw ex;
        } finally {
            try { conn.setAutoCommit(prevAuto); } catch (SQLException ignored) {}
        }
    }

    void updateEmployee(int id, String name, String department, String roleTitle) {
        String cleanName = name == null ? "" : name.trim();
        if (cleanName.isEmpty()) throw new IllegalArgumentException("Employee name cannot be empty.");
        String dept = (department == null || department.isBlank()) ? "General" : department.trim();
        String title = (roleTitle == null || roleTitle.isBlank()) ? "Staff" : roleTitle.trim();
        try (Connection conn = connect();
             PreparedStatement ps = conn.prepareStatement(
                     "UPDATE employees SET name = ?, department = ?, role_title = ? WHERE id = ?")) {
            ps.setString(1, cleanName);
            ps.setString(2, dept);
            ps.setString(3, title);
            ps.setInt(4, id);
            if (ps.executeUpdate() == 0) throw new IllegalArgumentException("Employee not found.");
        } catch (SQLException e) {
            if (e.getMessage() != null && e.getMessage().contains("UNIQUE")) {
                throw new IllegalArgumentException("Another employee with that name already exists.");
            }
            throw new IllegalStateException("Could not update employee: " + e.getMessage(), e);
        }
    }

    void deleteEmployee(int id) {
        try (Connection conn = connect();
             PreparedStatement ps = conn.prepareStatement("DELETE FROM employees WHERE id = ?")) {
            ps.setInt(1, id);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("Could not delete employee: " + e.getMessage(), e);
        }
    }

    // -------------------------------------------------------------- Schedules

    List<Schedule> listSchedules() {
        List<Schedule> list = new ArrayList<>();
        try (Connection conn = connect();
             Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("SELECT emp_id, shift_start, shift_end, days_off FROM schedules ORDER BY emp_id")) {
            while (rs.next()) {
                list.add(new Schedule(
                        rs.getInt("emp_id"),
                        LocalTime.parse(rs.getString("shift_start")),
                        LocalTime.parse(rs.getString("shift_end")),
                        Schedule.parseDaysOff(rs.getString("days_off"))
                ));
            }
            return list;
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    void updateSchedule(int empId, LocalTime start, LocalTime end, Set<DayOfWeek> daysOff) {
        if (!end.isAfter(start)) {
            throw new IllegalArgumentException("Shift end must be after shift start.");
        }
        Schedule temp = new Schedule(empId, start, end,
                daysOff == null ? EnumSet.noneOf(DayOfWeek.class) : daysOff);
        try (Connection conn = connect();
             PreparedStatement ps = conn.prepareStatement(
                     "UPDATE schedules SET shift_start = ?, shift_end = ?, days_off = ? WHERE emp_id = ?")) {
            ps.setString(1, start.toString());
            ps.setString(2, end.toString());
            ps.setString(3, temp.daysOffStorage());
            ps.setInt(4, empId);
            if (ps.executeUpdate() == 0) {
                try (PreparedStatement ins = conn.prepareStatement(
                        "INSERT INTO schedules(emp_id, shift_start, shift_end, days_off) VALUES(?,?,?,?)")) {
                    ins.setInt(1, empId);
                    ins.setString(2, start.toString());
                    ins.setString(3, end.toString());
                    ins.setString(4, temp.daysOffStorage());
                    ins.executeUpdate();
                }
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Could not update schedule: " + e.getMessage(), e);
        }
    }

    // -------------------------------------------------------------- Work Logs

    List<WorkLog> listWorkLogs() {
        List<WorkLog> list = new ArrayList<>();
        try (Connection conn = connect();
             Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery(
                     "SELECT id, emp_id, work_date, start_time, end_time, notes FROM work_logs ORDER BY work_date DESC, id DESC")) {
            while (rs.next()) {
                list.add(new WorkLog(
                        rs.getInt("id"),
                        rs.getInt("emp_id"),
                        LocalDate.parse(rs.getString("work_date")),
                        LocalTime.parse(rs.getString("start_time")),
                        LocalTime.parse(rs.getString("end_time")),
                        rs.getString("notes")
                ));
            }
            return list;
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    WorkLog addWorkLog(int empId, LocalDate date, LocalTime start, LocalTime end, String notes) {
        if (!end.isAfter(start)) {
            throw new IllegalArgumentException("End time must be after start time.");
        }
        String cleanNotes = notes == null ? "" : notes.trim();
        try (Connection conn = connect();
             PreparedStatement ps = conn.prepareStatement(
                     "INSERT INTO work_logs(emp_id, work_date, start_time, end_time, notes, created_at) VALUES(?,?,?,?,?,?)",
                     Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, empId);
            ps.setString(2, date.toString());
            ps.setString(3, start.toString());
            ps.setString(4, end.toString());
            ps.setString(5, cleanNotes);
            ps.setString(6, Instant.now().toString());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                int id = keys.next() ? keys.getInt(1) : 0;
                return new WorkLog(id, empId, date, start, end, cleanNotes);
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Could not save work log: " + e.getMessage(), e);
        }
    }

    void updateWorkLog(int logId, LocalTime start, LocalTime end, String notes) {
        if (!end.isAfter(start)) {
            throw new IllegalArgumentException("End time must be after start time.");
        }
        try (Connection conn = connect();
             PreparedStatement ps = conn.prepareStatement(
                     "UPDATE work_logs SET start_time = ?, end_time = ?, notes = ? WHERE id = ?")) {
            ps.setString(1, start.toString());
            ps.setString(2, end.toString());
            ps.setString(3, notes == null ? "" : notes.trim());
            ps.setInt(4, logId);
            if (ps.executeUpdate() == 0) throw new IllegalArgumentException("Work log not found.");
        } catch (SQLException e) {
            throw new IllegalStateException("Could not update work log: " + e.getMessage(), e);
        }
    }

    void deleteWorkLog(int logId) {
        try (Connection conn = connect();
             PreparedStatement ps = conn.prepareStatement("DELETE FROM work_logs WHERE id = ?")) {
            ps.setInt(1, logId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("Could not delete work log: " + e.getMessage(), e);
        }
    }

    // ------------------------------------------------------ Time Off Requests

    List<TimeOffRequest> listTimeOffRequests() {
        List<TimeOffRequest> list = new ArrayList<>();
        try (Connection conn = connect();
             Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery(
                     "SELECT id, emp_id, from_date, to_date, reason, status, reviewed_by, reviewed_at FROM time_off_requests ORDER BY id DESC")) {
            while (rs.next()) {
                list.add(new TimeOffRequest(
                        rs.getInt("id"),
                        rs.getInt("emp_id"),
                        LocalDate.parse(rs.getString("from_date")),
                        LocalDate.parse(rs.getString("to_date")),
                        rs.getString("reason"),
                        TimeOffRequest.Status.valueOf(rs.getString("status")),
                        rs.getString("reviewed_by"),
                        rs.getString("reviewed_at")
                ));
            }
            return list;
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    TimeOffRequest addTimeOffRequest(int empId, LocalDate from, LocalDate to, String reason) {
        if (to.isBefore(from)) {
            throw new IllegalArgumentException("'To' date cannot be before 'From' date.");
        }
        String cleanReason = reason == null ? "" : reason.trim();
        try (Connection conn = connect();
             PreparedStatement ps = conn.prepareStatement(
                     "INSERT INTO time_off_requests(emp_id, from_date, to_date, reason, status, created_at) VALUES(?,?,?,?,?,?)",
                     Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, empId);
            ps.setString(2, from.toString());
            ps.setString(3, to.toString());
            ps.setString(4, cleanReason);
            ps.setString(5, TimeOffRequest.Status.PENDING.name());
            ps.setString(6, Instant.now().toString());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                int id = keys.next() ? keys.getInt(1) : 0;
                return new TimeOffRequest(id, empId, from, to, cleanReason, TimeOffRequest.Status.PENDING);
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Could not create request: " + e.getMessage(), e);
        }
    }

    void reviewTimeOffRequest(int reqId, TimeOffRequest.Status status, String reviewedBy) {
        try (Connection conn = connect();
             PreparedStatement ps = conn.prepareStatement(
                     "UPDATE time_off_requests SET status = ?, reviewed_by = ?, reviewed_at = ? WHERE id = ?")) {
            ps.setString(1, status.name());
            ps.setString(2, reviewedBy);
            ps.setString(3, Instant.now().toString());
            ps.setInt(4, reqId);
            if (ps.executeUpdate() == 0) throw new IllegalArgumentException("Request not found.");
        } catch (SQLException e) {
            throw new IllegalStateException("Could not review request: " + e.getMessage(), e);
        }
    }
}
