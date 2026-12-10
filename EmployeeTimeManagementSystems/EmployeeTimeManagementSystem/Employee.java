class Employee implements java.io.Serializable {
    private static final long serialVersionUID = 1L;
    private final int id;
    private final String name;
    private String department;
    private String roleTitle;

    Employee(int id, String name) {
        this(id, name, "General", "Staff");
    }

    Employee(int id, String name, String department, String roleTitle) {
        this.id = id;
        this.name = name;
        this.department = (department == null || department.isBlank()) ? "General" : department.trim();
        this.roleTitle = (roleTitle == null || roleTitle.isBlank()) ? "Staff" : roleTitle.trim();
    }

    int getId() { return id; }
    String getName() { return name; }
    String getDepartment() { return department == null ? "General" : department; }
    String getRoleTitle() { return roleTitle == null ? "Staff" : roleTitle; }

    @Override
    public String toString() {
        return name + " (ID " + id + ")";
    }
}
