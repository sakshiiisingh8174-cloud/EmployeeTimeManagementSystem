import java.time.Instant;

class UserAccount {
    enum Role { HR, EMPLOYEE }

    private final int id;
    private final String username;
    private final Role role;
    private final Integer employeeId;
    private final boolean mustChangePassword;
    private final int failedAttempts;
    private final Instant lockedUntil;

    UserAccount(int id, String username, Role role, Integer employeeId,
                boolean mustChangePassword, int failedAttempts, Instant lockedUntil) {
        this.id = id;
        this.username = username;
        this.role = role;
        this.employeeId = employeeId;
        this.mustChangePassword = mustChangePassword;
        this.failedAttempts = failedAttempts;
        this.lockedUntil = lockedUntil;
    }

    int getId() { return id; }
    String getUsername() { return username; }
    Role getRole() { return role; }
    Integer getEmployeeId() { return employeeId; }
    boolean isMustChangePassword() { return mustChangePassword; }
    int getFailedAttempts() { return failedAttempts; }
    Instant getLockedUntil() { return lockedUntil; }
}
