import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Locale;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.table.DefaultTableModel;

class EmployeeDashboardPanel extends JPanel {
    private final DataStore store;
    private final UserAccount user;
    private final Employee employee;
    private final Runnable onLogout;

    private final JTextField logDateField = UiTheme.textField(10);
    private final JTextField logStartField = UiTheme.textField(6);
    private final JTextField logEndField = UiTheme.textField(6);
    private final JTextField logNotesField = UiTheme.textField(20);
    private final DefaultTableModel myLogsModel = new DefaultTableModel(
            new String[]{"Date", "In", "Out", "Hours", "Notes"}, 0) {
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };

    private final JTextField reqFromField = UiTheme.textField(10);
    private final JTextField reqToField = UiTheme.textField(10);
    private final JTextField reqReasonField = UiTheme.textField(24);
    private final DefaultTableModel myRequestsModel = new DefaultTableModel(
            new String[]{"ID", "From", "To", "Days", "Status", "Reason"}, 0) {
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };

    private final JTextField schFromField = UiTheme.textField(10);
    private final JTextField schToField = UiTheme.textField(10);
    private final DefaultTableModel myScheduleModel = new DefaultTableModel(
            new String[]{"Date", "Day", "Work Schedule"}, 0) {
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };

    private final ReportsPanel reportsPanel;

    EmployeeDashboardPanel(DataStore store, UserAccount user, Employee employee, Runnable onLogout) {
        this.store = store;
        this.user = user;
        this.employee = employee;
        this.onLogout = onLogout;
        this.reportsPanel = new ReportsPanel(store, employee);

        setLayout(new BorderLayout());
        setBackground(UiTheme.BG);

        add(buildHeader(), BorderLayout.NORTH);

        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Log Work Hours", buildLogHoursTab());
        tabs.addTab("Time Off", buildTimeOffTab());
        tabs.addTab("My Schedule", buildScheduleTab());
        tabs.addTab("My Reports", reportsPanel);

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
        JLabel title = new JLabel(employee.getName());
        title.setFont(UiTheme.FONT_TITLE);
        title.setForeground(UiTheme.TEXT);
        JLabel meta = new JLabel(employee.getDepartment() + " · " + employee.getRoleTitle() + " (" + user.getUsername() + ")");
        meta.setFont(UiTheme.FONT_SMALL);
        meta.setForeground(UiTheme.MUTED);
        left.add(title);
        left.add(meta);

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        right.setOpaque(false);
        JButton pwBtn = UiTheme.secondaryButton("Change Password");
        pwBtn.addActionListener(e -> UiTheme.promptChangePassword(this, store, user, false));
        JButton logoutBtn = UiTheme.secondaryButton("Logout");
        logoutBtn.addActionListener(e -> onLogout.run());
        right.add(pwBtn);
        right.add(logoutBtn);

        bar.add(left, BorderLayout.WEST);
        bar.add(right, BorderLayout.EAST);
        return bar;
    }

    private JPanel buildLogHoursTab() {
        JPanel panel = new JPanel(new BorderLayout(0, 12));
        panel.setBackground(UiTheme.BG);
        panel.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        JPanel form = UiTheme.cardPanel();
        form.setLayout(new GridBagLayout());
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(4, 6, 4, 6);
        g.anchor = GridBagConstraints.WEST;

        logDateField.setText(LocalDate.now().toString());
        logStartField.setText("09:00");
        logEndField.setText("17:00");

        g.gridy = 0; g.gridx = 0; form.add(new JLabel("Date (yyyy-MM-dd):"), g);
        g.gridx = 1; form.add(logDateField, g);
        g.gridx = 2; form.add(new JLabel("Start (HH:mm):"), g);
        g.gridx = 3; form.add(logStartField, g);
        g.gridx = 4; form.add(new JLabel("End (HH:mm):"), g);
        g.gridx = 5; form.add(logEndField, g);

        g.gridy = 1; g.gridx = 0; form.add(new JLabel("Notes:"), g);
        g.gridx = 1; g.gridwidth = 4; g.fill = GridBagConstraints.HORIZONTAL;
        form.add(logNotesField, g);

        JButton submitBtn = UiTheme.primaryButton("Log Work Hours");
        submitBtn.addActionListener(e -> submitWorkLog());
        g.gridx = 5; g.gridwidth = 1; g.fill = GridBagConstraints.NONE;
        form.add(submitBtn, g);

        JTable table = new JTable(myLogsModel);
        UiTheme.styleTable(table);

        panel.add(form, BorderLayout.NORTH);
        panel.add(new JScrollPane(table), BorderLayout.CENTER);
        return panel;
    }

    private JPanel buildTimeOffTab() {
        JPanel panel = new JPanel(new BorderLayout(0, 12));
        panel.setBackground(UiTheme.BG);
        panel.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        JPanel form = UiTheme.cardPanel();
        form.setLayout(new GridBagLayout());
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(4, 6, 4, 6);
        g.anchor = GridBagConstraints.WEST;

        LocalDate tomorrow = LocalDate.now().plusDays(1);
        reqFromField.setText(tomorrow.toString());
        reqToField.setText(tomorrow.toString());

        g.gridy = 0; g.gridx = 0; form.add(new JLabel("From (yyyy-MM-dd):"), g);
        g.gridx = 1; form.add(reqFromField, g);
        g.gridx = 2; form.add(new JLabel("To (yyyy-MM-dd):"), g);
        g.gridx = 3; form.add(reqToField, g);

        g.gridy = 1; g.gridx = 0; form.add(new JLabel("Reason:"), g);
        g.gridx = 1; g.gridwidth = 2; g.fill = GridBagConstraints.HORIZONTAL;
        form.add(reqReasonField, g);

        JButton submitBtn = UiTheme.primaryButton("Request Time Off");
        submitBtn.addActionListener(e -> submitTimeOff());
        g.gridx = 3; g.gridwidth = 1; g.fill = GridBagConstraints.NONE;
        form.add(submitBtn, g);

        JTable table = new JTable(myRequestsModel);
        UiTheme.styleTable(table);
        table.getColumnModel().getColumn(4).setCellRenderer(UiTheme.statusRenderer());

        panel.add(form, BorderLayout.NORTH);
        panel.add(new JScrollPane(table), BorderLayout.CENTER);
        return panel;
    }

    private JPanel buildScheduleTab() {
        JPanel panel = new JPanel(new BorderLayout(0, 12));
        panel.setBackground(UiTheme.BG);
        panel.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        JPanel top = UiTheme.cardPanel();
        top.setLayout(new FlowLayout(FlowLayout.LEFT, 8, 2));
        LocalDate today = LocalDate.now();
        schFromField.setText(today.toString());
        schToField.setText(today.plusDays(13).toString());

        top.add(new JLabel("From:"));
        top.add(schFromField);
        top.add(new JLabel("To:"));
        top.add(schToField);
        JButton viewBtn = UiTheme.primaryButton("View Schedule");
        viewBtn.addActionListener(e -> refreshScheduleView());
        top.add(viewBtn);

        JTable table = new JTable(myScheduleModel);
        UiTheme.styleTable(table);

        panel.add(top, BorderLayout.NORTH);
        panel.add(new JScrollPane(table), BorderLayout.CENTER);
        return panel;
    }

    private void submitWorkLog() {
        try {
            LocalDate date = LocalDate.parse(logDateField.getText().trim());
            LocalTime start = LocalTime.parse(logStartField.getText().trim());
            LocalTime end = LocalTime.parse(logEndField.getText().trim());
            WorkLog w = store.addWorkLog(employee.getId(), date, start, end, logNotesField.getText());
            logNotesField.setText("");
            refreshAll();
            UiTheme.showInfo(this, "Work Hours Logged",
                    String.format(Locale.ROOT, "Logged %.2f hours on %s.", w.hours(), date));
        } catch (Exception ex) {
            UiTheme.showError(this, "Invalid work log entry: " + ex.getMessage());
        }
    }

    private void submitTimeOff() {
        try {
            LocalDate from = LocalDate.parse(reqFromField.getText().trim());
            LocalDate to = LocalDate.parse(reqToField.getText().trim());
            String reason = reqReasonField.getText().trim();
            if (reason.isEmpty()) {
                UiTheme.showError(this, "Please enter a reason for time off.");
                return;
            }
            TimeOffRequest r = store.addTimeOffRequest(employee.getId(), from, to, reason);
            reqReasonField.setText("");
            refreshAll();
            UiTheme.showInfo(this, "Request Submitted",
                    "Request #" + r.getId() + " submitted (" + r.days() + " day(s)). Status: PENDING.");
        } catch (Exception ex) {
            UiTheme.showError(this, "Invalid time off request: " + ex.getMessage());
        }
    }

    private void refreshAll() {
        store.refresh();
        myLogsModel.setRowCount(0);
        for (WorkLog w : store.logs) {
            if (w.getEmpId() != employee.getId()) continue;
            myLogsModel.addRow(new Object[]{
                    w.getDate().toString(), w.getStart().toString(), w.getEnd().toString(),
                    String.format(Locale.ROOT, "%.2f", w.hours()), w.getNotes()
            });
        }

        myRequestsModel.setRowCount(0);
        for (TimeOffRequest r : store.requests) {
            if (r.getEmpId() != employee.getId()) continue;
            myRequestsModel.addRow(new Object[]{
                    r.getId(), r.getFrom(), r.getTo(), r.days(), r.getStatus(), r.getReason()
            });
        }

        refreshScheduleView();
        reportsPanel.runReport();
    }

    private void refreshScheduleView() {
        LocalDate from;
        LocalDate to;
        try {
            from = LocalDate.parse(schFromField.getText().trim());
            to = LocalDate.parse(schToField.getText().trim());
        } catch (Exception ex) {
            UiTheme.showError(this, "Use yyyy-MM-dd format for dates.");
            return;
        }
        if (to.isBefore(from)) {
            UiTheme.showError(this, "'To' date cannot be before 'From' date.");
            return;
        }
        if (to.isAfter(from.plusDays(90))) {
            UiTheme.showError(this, "Choose a range of at most 90 days.");
            return;
        }

        Schedule s = store.findSchedule(employee.getId());
        myScheduleModel.setRowCount(0);
        for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1)) {
            String info;
            if (isOnApprovedTimeOff(d)) info = "Approved time off";
            else if (s == null) info = "No schedule set";
            else if (s.getDaysOff().contains(d.getDayOfWeek())) info = "Day off";
            else info = s.getShiftStart() + " - " + s.getShiftEnd();

            myScheduleModel.addRow(new Object[]{
                    d.toString(), d.getDayOfWeek().toString().substring(0, 3), info
            });
        }
    }

    private boolean isOnApprovedTimeOff(LocalDate d) {
        for (TimeOffRequest r : store.requests) {
            if (r.getEmpId() == employee.getId()
                    && r.getStatus() == TimeOffRequest.Status.APPROVED
                    && r.covers(d)) {
                return true;
            }
        }
        return false;
    }
}
