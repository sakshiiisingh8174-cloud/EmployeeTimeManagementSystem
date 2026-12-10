import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.table.DefaultTableModel;

class HrDashboardPanel extends JPanel {
    private final DataStore store;
    private final UserAccount currentUser;
    private final Runnable onLogout;

    private final DefaultTableModel empModel = new DefaultTableModel(
            new String[]{"ID", "Name", "Username", "Department", "Title", "Shift", "Days Off"}, 0) {
        @Override public boolean isCellEditable(int r, int c) { return false; }
        @Override public Class<?> getColumnClass(int c) { return c == 0 ? Integer.class : String.class; }
    };
    private final JTable empTable = new JTable(empModel);

    private final DefaultTableModel reqModel = new DefaultTableModel(
            new String[]{"ID", "Employee", "From", "To", "Days", "Status", "Reason", "Reviewed By"}, 0) {
        @Override public boolean isCellEditable(int r, int c) { return false; }
        @Override public Class<?> getColumnClass(int c) { return (c == 0 || c == 4) ? Integer.class : Object.class; }
    };
    private final JTable reqTable = new JTable(reqModel);
    private final JComboBox<String> reqStatusFilter = new JComboBox<>(new String[]{"All", "PENDING", "APPROVED", "DENIED"});

    private final DefaultTableModel schModel = new DefaultTableModel(
            new String[]{"Emp ID", "Employee", "Shift Start", "Shift End", "Days Off"}, 0) {
        @Override public boolean isCellEditable(int r, int c) { return false; }
        @Override public Class<?> getColumnClass(int c) { return c == 0 ? Integer.class : String.class; }
    };
    private final JTable schTable = new JTable(schModel);
    private final JLabel schSelectedLabel = new JLabel("Select an employee above to edit schedule");
    private final JTextField schStartField = UiTheme.textField(6);
    private final JTextField schEndField = UiTheme.textField(6);
    private final Map<DayOfWeek, JCheckBox> dayChecks = new EnumMap<>(DayOfWeek.class);
    private Integer selectedScheduleEmpId = null;

    private final DefaultTableModel logModel = new DefaultTableModel(
            new String[]{"Log ID", "Employee", "Date", "In", "Out", "Hours", "Notes"}, 0) {
        @Override public boolean isCellEditable(int r, int c) { return false; }
        @Override public Class<?> getColumnClass(int c) { return c == 0 ? Integer.class : String.class; }
    };
    private final JTable logTable = new JTable(logModel);

    private final ReportsPanel reportsPanel;

    HrDashboardPanel(DataStore store, UserAccount currentUser, Runnable onLogout) {
        this.store = store;
        this.currentUser = currentUser;
        this.onLogout = onLogout;
        this.reportsPanel = new ReportsPanel(store, null);

        setLayout(new BorderLayout());
        setBackground(UiTheme.BG);

        add(buildHeader(), BorderLayout.NORTH);

        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Employees", buildEmployeesTab());
        tabs.addTab("Time Off Requests", buildRequestsTab());
        tabs.addTab("Schedules", buildSchedulesTab());
        tabs.addTab("Time Logs", buildLogsTab());
        tabs.addTab("Reports & Export", reportsPanel);

        add(tabs, BorderLayout.CENTER);
        refreshAll();
    }

    private JPanel buildHeader() {
        JPanel bar = new JPanel(new BorderLayout());
        bar.setBackground(UiTheme.CARD_BG);
        bar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, UiTheme.BORDER),
                BorderFactory.createEmptyBorder(12, 18, 12, 18)));

        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        left.setOpaque(false);
        JLabel title = new JLabel("HR Manager Console");
        title.setFont(UiTheme.FONT_TITLE);
        title.setForeground(UiTheme.TEXT);
        JLabel userLbl = new JLabel("Signed in as " + currentUser.getUsername());
        userLbl.setFont(UiTheme.FONT_SMALL);
        userLbl.setForeground(UiTheme.MUTED);
        left.add(title);
        left.add(userLbl);

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        right.setOpaque(false);
        JButton pwBtn = UiTheme.secondaryButton("Change Password");
        pwBtn.addActionListener(e -> UiTheme.promptChangePassword(this, store, currentUser, false));
        JButton logoutBtn = UiTheme.secondaryButton("Logout");
        logoutBtn.addActionListener(e -> onLogout.run());
        right.add(pwBtn);
        right.add(logoutBtn);

        bar.add(left, BorderLayout.WEST);
        bar.add(right, BorderLayout.EAST);
        return bar;
    }

    private JPanel buildEmployeesTab() {
        JPanel panel = new JPanel(new BorderLayout(0, 10));
        panel.setBackground(UiTheme.BG);
        panel.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        UiTheme.styleTable(empTable);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        actions.setOpaque(false);
        JButton addBtn = UiTheme.primaryButton("Add Employee");
        addBtn.addActionListener(e -> addEmployeeDialog());
        JButton editBtn = UiTheme.secondaryButton("Edit Employee");
        editBtn.addActionListener(e -> editEmployeeDialog());
        JButton resetPwBtn = UiTheme.secondaryButton("Reset Password");
        resetPwBtn.addActionListener(e -> resetPasswordDialog());
        JButton delBtn = UiTheme.dangerButton("Delete Employee");
        delBtn.addActionListener(e -> deleteSelectedEmployee());

        actions.add(addBtn);
        actions.add(editBtn);
        actions.add(resetPwBtn);
        actions.add(delBtn);

        panel.add(actions, BorderLayout.NORTH);
        panel.add(new JScrollPane(empTable), BorderLayout.CENTER);
        return panel;
    }

    private JPanel buildRequestsTab() {
        JPanel panel = new JPanel(new BorderLayout(0, 10));
        panel.setBackground(UiTheme.BG);
        panel.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        UiTheme.styleTable(reqTable);
        reqTable.getColumnModel().getColumn(5).setCellRenderer(UiTheme.statusRenderer());

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        actions.setOpaque(false);
        actions.add(new JLabel("Filter:"));
        reqStatusFilter.addActionListener(e -> refreshRequests());
        actions.add(reqStatusFilter);

        JButton approveBtn = UiTheme.primaryButton("Approve");
        approveBtn.addActionListener(e -> reviewSelectedRequest(TimeOffRequest.Status.APPROVED));
        JButton denyBtn = UiTheme.dangerButton("Deny");
        denyBtn.addActionListener(e -> reviewSelectedRequest(TimeOffRequest.Status.DENIED));

        actions.add(approveBtn);
        actions.add(denyBtn);

        panel.add(actions, BorderLayout.NORTH);
        panel.add(new JScrollPane(reqTable), BorderLayout.CENTER);
        return panel;
    }

    private JPanel buildSchedulesTab() {
        JPanel panel = new JPanel(new BorderLayout(0, 12));
        panel.setBackground(UiTheme.BG);
        panel.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        UiTheme.styleTable(schTable);
        schTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) populateScheduleEditor();
        });

        JPanel editor = UiTheme.cardPanel();
        editor.setLayout(new GridBagLayout());
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(4, 6, 4, 6);
        g.anchor = GridBagConstraints.WEST;

        schSelectedLabel.setFont(UiTheme.FONT_BOLD);
        g.gridx = 0; g.gridy = 0; g.gridwidth = 6;
        editor.add(schSelectedLabel, g);

        g.gridwidth = 1;
        g.gridy = 1; g.gridx = 0; editor.add(new JLabel("Shift Start (HH:mm):"), g);
        g.gridx = 1; editor.add(schStartField, g);
        g.gridx = 2; editor.add(new JLabel("Shift End (HH:mm):"), g);
        g.gridx = 3; editor.add(schEndField, g);

        JPanel daysPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        daysPanel.setOpaque(false);
        daysPanel.add(new JLabel("Days Off:"));
        for (DayOfWeek d : DayOfWeek.values()) {
            JCheckBox cb = new JCheckBox(d.name().substring(0, 3));
            cb.setOpaque(false);
            dayChecks.put(d, cb);
            daysPanel.add(cb);
        }
        g.gridy = 2; g.gridx = 0; g.gridwidth = 5;
        editor.add(daysPanel, g);

        JButton saveBtn = UiTheme.primaryButton("Save Schedule");
        saveBtn.addActionListener(e -> saveSchedule());
        g.gridx = 5; g.gridwidth = 1;
        editor.add(saveBtn, g);

        panel.add(new JScrollPane(schTable), BorderLayout.CENTER);
        panel.add(editor, BorderLayout.SOUTH);
        return panel;
    }

    private JPanel buildLogsTab() {
        JPanel panel = new JPanel(new BorderLayout(0, 10));
        panel.setBackground(UiTheme.BG);
        panel.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        UiTheme.styleTable(logTable);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        actions.setOpaque(false);
        JButton addBtn = UiTheme.primaryButton("Add Log");
        addBtn.addActionListener(e -> addLogDialog());
        JButton editBtn = UiTheme.secondaryButton("Correct Selected");
        editBtn.addActionListener(e -> editLogDialog());
        JButton delBtn = UiTheme.dangerButton("Delete Selected");
        delBtn.addActionListener(e -> deleteSelectedLog());

        actions.add(addBtn);
        actions.add(editBtn);
        actions.add(delBtn);

        panel.add(actions, BorderLayout.NORTH);
        panel.add(new JScrollPane(logTable), BorderLayout.CENTER);
        return panel;
    }

    void refreshAll() {
        store.refresh();
        refreshEmployees();
        refreshRequests();
        refreshSchedules();
        refreshLogs();
        reportsPanel.reloadEmployeeOptions();
        reportsPanel.runReport();
    }

    private void refreshEmployees() {
        Map<Integer, String> usernames = new HashMap<>();
        for (UserAccount u : store.listUsers()) {
            if (u.getEmployeeId() != null) usernames.put(u.getEmployeeId(), u.getUsername());
        }
        empModel.setRowCount(0);
        for (Employee e : store.employees) {
            Schedule s = store.findSchedule(e.getId());
            String shift = s == null ? "-" : (s.getShiftStart() + "-" + s.getShiftEnd());
            String off = s == null ? "-" : s.daysOffText();
            empModel.addRow(new Object[]{
                    e.getId(), e.getName(), usernames.getOrDefault(e.getId(), "-"),
                    e.getDepartment(), e.getRoleTitle(), shift, off
            });
        }
    }

    private void refreshRequests() {
        String filter = (String) reqStatusFilter.getSelectedItem();
        reqModel.setRowCount(0);
        for (TimeOffRequest r : store.requests) {
            if (filter != null && !"All".equals(filter) && !r.getStatus().name().equals(filter)) continue;
            reqModel.addRow(new Object[]{
                    r.getId(), store.nameOf(r.getEmpId()), r.getFrom(), r.getTo(),
                    r.days(), r.getStatus(), r.getReason(), r.getReviewedBy()
            });
        }
    }

    private void refreshSchedules() {
        schModel.setRowCount(0);
        for (Schedule s : store.schedules) {
            schModel.addRow(new Object[]{
                    s.getEmpId(), store.nameOf(s.getEmpId()),
                    s.getShiftStart().toString(), s.getShiftEnd().toString(), s.daysOffText()
            });
        }
    }

    private void refreshLogs() {
        logModel.setRowCount(0);
        for (WorkLog w : store.logs) {
            logModel.addRow(new Object[]{
                    w.getId(), store.nameOf(w.getEmpId()), w.getDate().toString(),
                    w.getStart().toString(), w.getEnd().toString(),
                    String.format(Locale.ROOT, "%.2f", w.hours()), w.getNotes()
            });
        }
    }

    private Integer selectedEmployeeId() {
        int vr = empTable.getSelectedRow();
        if (vr < 0) return null;
        return (Integer) empModel.getValueAt(empTable.convertRowIndexToModel(vr), 0);
    }

    private void addEmployeeDialog() {
        JPanel form = new JPanel(new GridBagLayout());
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(4, 4, 4, 4);
        g.fill = GridBagConstraints.HORIZONTAL;

        JTextField nameF = UiTheme.textField(18);
        JTextField userF = UiTheme.textField(18);
        JTextField deptF = UiTheme.textField(18);
        deptF.setText("General");
        JTextField titleF = UiTheme.textField(18);
        titleF.setText("Staff");
        JPasswordField pwF = UiTheme.passwordField(18);

        UiTheme.addFormRow(form, g, 0, "Full Name:", nameF);
        UiTheme.addFormRow(form, g, 1, "Username (blank = auto):", userF);
        UiTheme.addFormRow(form, g, 2, "Department:", deptF);
        UiTheme.addFormRow(form, g, 3, "Role Title:", titleF);
        UiTheme.addFormRow(form, g, 4, "Initial Password (min 6):", pwF);

        int res = JOptionPane.showConfirmDialog(this, form, "Add Employee",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        char[] pw = pwF.getPassword();
        try {
            if (res != JOptionPane.OK_OPTION) return;
            Employee emp = store.addEmployee(nameF.getText(), deptF.getText(), titleF.getText(), userF.getText(), pw);
            UserAccount ua = store.findUserByEmployeeId(emp.getId());
            refreshAll();
            UiTheme.showInfo(this, "Employee Added",
                    "Added " + emp.getName() + " (ID " + emp.getId() + ").\nLogin username: "
                            + (ua == null ? "-" : ua.getUsername()));
        } catch (Exception ex) {
            UiTheme.showError(this, ex.getMessage());
        } finally {
            Arrays.fill(pw, '\0');
        }
    }

    private void editEmployeeDialog() {
        Integer id = selectedEmployeeId();
        if (id == null) { UiTheme.showError(this, "Select an employee first."); return; }
        Employee emp = store.findEmployee(id);
        if (emp == null) return;

        JPanel form = new JPanel(new GridBagLayout());
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(4, 4, 4, 4);
        g.fill = GridBagConstraints.HORIZONTAL;

        JTextField nameF = UiTheme.textField(18); nameF.setText(emp.getName());
        JTextField deptF = UiTheme.textField(18); deptF.setText(emp.getDepartment());
        JTextField titleF = UiTheme.textField(18); titleF.setText(emp.getRoleTitle());

        UiTheme.addFormRow(form, g, 0, "Full Name:", nameF);
        UiTheme.addFormRow(form, g, 1, "Department:", deptF);
        UiTheme.addFormRow(form, g, 2, "Role Title:", titleF);

        if (JOptionPane.showConfirmDialog(this, form, "Edit Employee",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) == JOptionPane.OK_OPTION) {
            try {
                store.updateEmployee(id, nameF.getText(), deptF.getText(), titleF.getText());
                refreshAll();
            } catch (Exception ex) {
                UiTheme.showError(this, ex.getMessage());
            }
        }
    }

    private void resetPasswordDialog() {
        Integer id = selectedEmployeeId();
        if (id == null) { UiTheme.showError(this, "Select an employee first."); return; }
        UserAccount ua = store.findUserByEmployeeId(id);
        if (ua == null) { UiTheme.showError(this, "No login account found for this employee."); return; }

        JPasswordField pwF = UiTheme.passwordField(18);
        JPanel form = new JPanel(new GridBagLayout());
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(4, 4, 4, 4);
        g.fill = GridBagConstraints.HORIZONTAL;
        UiTheme.addFormRow(form, g, 0, "New Temp Password for " + ua.getUsername() + ":", pwF);

        int res = JOptionPane.showConfirmDialog(this, form, "Reset Password",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        char[] pw = pwF.getPassword();
        try {
            if (res != JOptionPane.OK_OPTION) return;
            String err = store.resetPassword(ua.getId(), pw, true);
            if (err != null) UiTheme.showError(this, err);
            else UiTheme.showInfo(this, "Password Reset", "Temporary password set for " + ua.getUsername() + ".");
        } finally {
            Arrays.fill(pw, '\0');
        }
    }

    private void deleteSelectedEmployee() {
        Integer id = selectedEmployeeId();
        if (id == null) { UiTheme.showError(this, "Select an employee first."); return; }
        Employee emp = store.findEmployee(id);
        if (emp == null) return;
        int ok = JOptionPane.showConfirmDialog(this,
                "Delete employee " + emp.getName() + " and all their schedules, logs, and requests?",
                "Confirm Delete", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (ok == JOptionPane.YES_OPTION) {
            store.deleteEmployee(id);
            refreshAll();
        }
    }

    private void reviewSelectedRequest(TimeOffRequest.Status status) {
        int vr = reqTable.getSelectedRow();
        if (vr < 0) { UiTheme.showError(this, "Select a time off request first."); return; }
        int reqId = (Integer) reqModel.getValueAt(reqTable.convertRowIndexToModel(vr), 0);
        store.reviewTimeOffRequest(reqId, status, currentUser.getUsername());
        refreshAll();
    }

    private void populateScheduleEditor() {
        int vr = schTable.getSelectedRow();
        if (vr < 0) return;
        int mr = schTable.convertRowIndexToModel(vr);
        int empId = (Integer) schModel.getValueAt(mr, 0);
        Schedule s = store.findSchedule(empId);
        if (s == null) return;
        selectedScheduleEmpId = empId;
        schSelectedLabel.setText("Editing schedule for " + store.nameOf(empId) + " (ID " + empId + ")");
        schStartField.setText(s.getShiftStart().toString());
        schEndField.setText(s.getShiftEnd().toString());
        for (DayOfWeek d : DayOfWeek.values()) {
            dayChecks.get(d).setSelected(s.getDaysOff().contains(d));
        }
    }

    private void saveSchedule() {
        if (selectedScheduleEmpId == null) {
            UiTheme.showError(this, "Select an employee in the schedule table first.");
            return;
        }
        try {
            LocalTime start = LocalTime.parse(schStartField.getText().trim());
            LocalTime end = LocalTime.parse(schEndField.getText().trim());
            Set<DayOfWeek> off = EnumSet.noneOf(DayOfWeek.class);
            for (Map.Entry<DayOfWeek, JCheckBox> entry : dayChecks.entrySet()) {
                if (entry.getValue().isSelected()) off.add(entry.getKey());
            }
            store.updateSchedule(selectedScheduleEmpId, start, end, off);
            refreshAll();
            UiTheme.showInfo(this, "Schedule Saved", "Updated schedule for " + store.nameOf(selectedScheduleEmpId) + ".");
        } catch (Exception ex) {
            UiTheme.showError(this, "Invalid schedule input: " + ex.getMessage());
        }
    }

    private void addLogDialog() {
        if (store.employees.isEmpty()) { UiTheme.showError(this, "No employees available."); return; }
        JComboBox<Employee> empBox = new JComboBox<>(store.employees.toArray(new Employee[0]));
        JTextField dateF = UiTheme.textField(10); dateF.setText(LocalDate.now().toString());
        JTextField startF = UiTheme.textField(6); startF.setText("09:00");
        JTextField endF = UiTheme.textField(6); endF.setText("17:00");
        JTextField notesF = UiTheme.textField(18);

        JPanel form = new JPanel(new GridBagLayout());
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(4, 4, 4, 4);
        g.fill = GridBagConstraints.HORIZONTAL;
        UiTheme.addFormRow(form, g, 0, "Employee:", empBox);
        UiTheme.addFormRow(form, g, 1, "Date (yyyy-MM-dd):", dateF);
        UiTheme.addFormRow(form, g, 2, "Start (HH:mm):", startF);
        UiTheme.addFormRow(form, g, 3, "End (HH:mm):", endF);
        UiTheme.addFormRow(form, g, 4, "Notes:", notesF);

        if (JOptionPane.showConfirmDialog(this, form, "Add Work Log",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) == JOptionPane.OK_OPTION) {
            try {
                Employee emp = (Employee) empBox.getSelectedItem();
                store.addWorkLog(emp.getId(), LocalDate.parse(dateF.getText().trim()),
                        LocalTime.parse(startF.getText().trim()), LocalTime.parse(endF.getText().trim()),
                        notesF.getText());
                refreshAll();
            } catch (Exception ex) {
                UiTheme.showError(this, "Invalid work log: " + ex.getMessage());
            }
        }
    }

    private void editLogDialog() {
        int vr = logTable.getSelectedRow();
        if (vr < 0) { UiTheme.showError(this, "Select a work log first."); return; }
        int mr = logTable.convertRowIndexToModel(vr);
        int logId = (Integer) logModel.getValueAt(mr, 0);

        JTextField startF = UiTheme.textField(6); startF.setText((String) logModel.getValueAt(mr, 3));
        JTextField endF = UiTheme.textField(6); endF.setText((String) logModel.getValueAt(mr, 4));
        JTextField notesF = UiTheme.textField(18); notesF.setText((String) logModel.getValueAt(mr, 6));

        JPanel form = new JPanel(new GridBagLayout());
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(4, 4, 4, 4);
        g.fill = GridBagConstraints.HORIZONTAL;
        UiTheme.addFormRow(form, g, 0, "Start (HH:mm):", startF);
        UiTheme.addFormRow(form, g, 1, "End (HH:mm):", endF);
        UiTheme.addFormRow(form, g, 2, "Notes:", notesF);

        if (JOptionPane.showConfirmDialog(this, form, "Correct Work Log #" + logId,
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) == JOptionPane.OK_OPTION) {
            try {
                store.updateWorkLog(logId, LocalTime.parse(startF.getText().trim()),
                        LocalTime.parse(endF.getText().trim()), notesF.getText());
                refreshAll();
            } catch (Exception ex) {
                UiTheme.showError(this, "Invalid time: " + ex.getMessage());
            }
        }
    }

    private void deleteSelectedLog() {
        int vr = logTable.getSelectedRow();
        if (vr < 0) { UiTheme.showError(this, "Select a work log first."); return; }
        int logId = (Integer) logModel.getValueAt(logTable.convertRowIndexToModel(vr), 0);
        if (JOptionPane.showConfirmDialog(this, "Delete work log #" + logId + "?",
                "Confirm Delete", JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION) {
            store.deleteWorkLog(logId);
            refreshAll();
        }
    }
}
