import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.io.File;
import java.time.LocalDate;
import java.util.Locale;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.table.DefaultTableModel;

/**
 * Interactive report generator with visual bar chart, summary KPIs,
 * detailed tables, printing, and CSV / HTML / JSON / TXT export.
 */
class ReportsPanel extends JPanel {
    private static class EmployeeOption {
        final Integer id;
        final String label;

        EmployeeOption(Integer id, String label) {
            this.id = id;
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    private final DataStore store;
    private final Employee lockedEmployee;

    private final JComboBox<EmployeeOption> empCombo = new JComboBox<>();
    private final JTextField fromField = UiTheme.textField(10);
    private final JTextField toField = UiTheme.textField(10);

    private final JLabel kpiHours = new JLabel("0.00 h");
    private final JLabel kpiLogs = new JLabel("0");
    private final JLabel kpiLeave = new JLabel("0 d");

    private final ReportChartPanel chartPanel = new ReportChartPanel();
    private final DefaultTableModel summaryModel = new DefaultTableModel(
            new String[]{"Employee", "Department", "Shifts", "Total Hours", "Avg / Shift", "Approved Leave (d)"}, 0) {
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };
    private final DefaultTableModel logsModel = new DefaultTableModel(
            new String[]{"Date", "Employee", "In", "Out", "Hours", "Notes"}, 0) {
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };
    private final DefaultTableModel requestsModel = new DefaultTableModel(
            new String[]{"ID", "Employee", "From", "To", "Days", "Status", "Reason"}, 0) {
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };

    private ReportService.ReportData currentReport;

    ReportsPanel(DataStore store, Employee lockedEmployee) {
        this.store = store;
        this.lockedEmployee = lockedEmployee;

        setLayout(new BorderLayout(0, 12));
        setBackground(UiTheme.BG);
        setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        LocalDate today = LocalDate.now();
        fromField.setText(today.withDayOfMonth(1).toString());
        toField.setText(today.toString());

        add(buildFilterBar(), BorderLayout.NORTH);
        add(buildCenterContent(), BorderLayout.CENTER);
        add(buildExportBar(), BorderLayout.SOUTH);

        reloadEmployeeOptions();
        runReport();
    }

    private JPanel buildFilterBar() {
        JPanel card = UiTheme.cardPanel();
        card.setLayout(new BorderLayout(0, 10));

        JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 2));
        controls.setOpaque(false);

        if (lockedEmployee == null) {
            controls.add(new JLabel("Employee:"));
            controls.add(empCombo);
        }
        controls.add(new JLabel("From:"));
        controls.add(fromField);
        controls.add(new JLabel("To:"));
        controls.add(toField);

        JButton runBtn = UiTheme.primaryButton("Run Report");
        runBtn.addActionListener(e -> runReport());
        controls.add(runBtn);

        JButton weekBtn = UiTheme.secondaryButton("Last 7 Days");
        weekBtn.addActionListener(e -> {
            LocalDate now = LocalDate.now();
            fromField.setText(now.minusDays(6).toString());
            toField.setText(now.toString());
            runReport();
        });
        controls.add(weekBtn);

        JButton monthBtn = UiTheme.secondaryButton("This Month");
        monthBtn.addActionListener(e -> {
            LocalDate now = LocalDate.now();
            fromField.setText(now.withDayOfMonth(1).toString());
            toField.setText(now.toString());
            runReport();
        });
        controls.add(monthBtn);

        JPanel kpis = new JPanel(new GridLayout(1, 3, 12, 0));
        kpis.setOpaque(false);
        kpis.add(kpiCard("Total Hours", kpiHours));
        kpis.add(kpiCard("Work Logs", kpiLogs));
        kpis.add(kpiCard("Approved Leave", kpiLeave));

        card.add(controls, BorderLayout.NORTH);
        card.add(kpis, BorderLayout.CENTER);
        return card;
    }

    private JPanel kpiCard(String title, JLabel valueLabel) {
        JPanel p = new JPanel(new BorderLayout(0, 4));
        p.setBackground(UiTheme.SURFACE_ALT);
        p.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(UiTheme.BORDER, 1),
                BorderFactory.createEmptyBorder(8, 12, 8, 12)));
        JLabel t = new JLabel(title);
        t.setFont(UiTheme.FONT_SMALL);
        t.setForeground(UiTheme.MUTED);
        valueLabel.setFont(UiTheme.FONT_TITLE);
        valueLabel.setForeground(UiTheme.TEXT);
        p.add(t, BorderLayout.NORTH);
        p.add(valueLabel, BorderLayout.CENTER);
        return p;
    }

    private JTabbedPane buildCenterContent() {
        JTable summaryTable = new JTable(summaryModel);
        UiTheme.styleTable(summaryTable);

        JScrollPane chartScroll = new JScrollPane(chartPanel);
        chartScroll.setBorder(BorderFactory.createLineBorder(UiTheme.BORDER, 1));
        JScrollPane sumScroll = new JScrollPane(summaryTable);
        sumScroll.setBorder(BorderFactory.createLineBorder(UiTheme.BORDER, 1));

        JSplitPane overviewSplit = new JSplitPane(JSplitPane.VERTICAL_SPLIT, chartScroll, sumScroll);
        overviewSplit.setResizeWeight(0.55);
        overviewSplit.setDividerLocation(210);
        overviewSplit.setBorder(null);

        JTable logsTable = new JTable(logsModel);
        UiTheme.styleTable(logsTable);
        JTable reqTable = new JTable(requestsModel);
        UiTheme.styleTable(reqTable);
        reqTable.getColumnModel().getColumn(5).setCellRenderer(UiTheme.statusRenderer());

        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Chart & Summary", overviewSplit);
        tabs.addTab("Work Logs", new JScrollPane(logsTable));
        tabs.addTab("Time Off Requests", new JScrollPane(reqTable));
        return tabs;
    }

    private JPanel buildExportBar() {
        JPanel bar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        bar.setOpaque(false);

        JButton csvBtn = UiTheme.secondaryButton("Export CSV");
        csvBtn.addActionListener(e -> exportWithChooser("csv", "CSV Files (*.csv)"));

        JButton htmlBtn = UiTheme.secondaryButton("Export HTML (Printable)");
        htmlBtn.addActionListener(e -> exportWithChooser("html", "HTML Files (*.html)"));

        JButton jsonBtn = UiTheme.secondaryButton("Export JSON");
        jsonBtn.addActionListener(e -> exportWithChooser("json", "JSON Files (*.json)"));

        JButton txtBtn = UiTheme.secondaryButton("Export TXT");
        txtBtn.addActionListener(e -> exportWithChooser("txt", "Text Files (*.txt)"));

        bar.add(csvBtn);
        bar.add(htmlBtn);
        bar.add(jsonBtn);
        bar.add(txtBtn);
        return bar;
    }

    void reloadEmployeeOptions() {
        if (lockedEmployee != null) return;
        Object selected = empCombo.getSelectedItem();
        Integer selectedId = selected instanceof EmployeeOption opt ? opt.id : 0;

        empCombo.removeAllItems();
        EmployeeOption all = new EmployeeOption(0, "All Employees");
        empCombo.addItem(all);
        EmployeeOption toSelect = all;

        for (Employee e : store.employees) {
            EmployeeOption opt = new EmployeeOption(e.getId(), e.getName() + " (#" + e.getId() + ")");
            empCombo.addItem(opt);
            if (selectedId != null && selectedId == e.getId()) {
                toSelect = opt;
            }
        }
        empCombo.setSelectedItem(toSelect);
    }

    void runReport() {
        LocalDate from;
        LocalDate to;
        try {
            from = LocalDate.parse(fromField.getText().trim());
            to = LocalDate.parse(toField.getText().trim());
        } catch (Exception ex) {
            UiTheme.showError(this, "Dates must use yyyy-MM-dd format (e.g. 2026-12-01).");
            return;
        }
        if (to.isBefore(from)) {
            UiTheme.showError(this, "'To' date cannot be before 'From' date.");
            return;
        }

        Integer empId = 0;
        if (lockedEmployee != null) {
            empId = lockedEmployee.getId();
        } else if (empCombo.getSelectedItem() instanceof EmployeeOption opt) {
            empId = opt.id;
        }

        currentReport = ReportService.build(store, empId, from, to);
        kpiHours.setText(String.format(Locale.ROOT, "%.2f h", currentReport.totalHours));
        kpiLogs.setText(String.valueOf(currentReport.totalLogs));
        kpiLeave.setText(currentReport.totalApprovedLeaveDays + " d");

        chartPanel.setSummaries(currentReport.summaries);

        summaryModel.setRowCount(0);
        for (ReportService.EmployeeSummary s : currentReport.summaries) {
            summaryModel.addRow(new Object[]{
                    s.name,
                    s.department,
                    s.logCount,
                    String.format(Locale.ROOT, "%.2f", s.totalHours),
                    String.format(Locale.ROOT, "%.2f", s.avgHours()),
                    s.approvedLeaveDays
            });
        }

        logsModel.setRowCount(0);
        for (WorkLog w : currentReport.logs) {
            logsModel.addRow(new Object[]{
                    w.getDate(),
                    currentReport.employeeNames.getOrDefault(w.getEmpId(), "Unknown"),
                    w.getStart(),
                    w.getEnd(),
                    String.format(Locale.ROOT, "%.2f", w.hours()),
                    w.getNotes()
            });
        }

        requestsModel.setRowCount(0);
        for (TimeOffRequest r : currentReport.requests) {
            requestsModel.addRow(new Object[]{
                    r.getId(),
                    currentReport.employeeNames.getOrDefault(r.getEmpId(), "Unknown"),
                    r.getFrom(),
                    r.getTo(),
                    r.days(),
                    r.getStatus(),
                    r.getReason()
            });
        }
    }

    private void exportWithChooser(String ext, String filterDesc) {
        if (currentReport == null) runReport();
        if (currentReport == null) return;

        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Export Report (" + ext.toUpperCase(Locale.ROOT) + ")");
        chooser.setFileFilter(new FileNameExtensionFilter(filterDesc, ext));
        chooser.setSelectedFile(new File("time-report-" + currentReport.from + "-to-" + currentReport.to + "." + ext));

        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
        File chosen = chooser.getSelectedFile();
        if (!chosen.getName().toLowerCase(Locale.ROOT).endsWith("." + ext)) {
            chosen = new File(chosen.getParentFile(), chosen.getName() + "." + ext);
        }

        try {
            switch (ext) {
                case "csv" -> ReportService.exportCsv(currentReport, chosen.toPath());
                case "html" -> ReportService.exportHtml(currentReport, chosen.toPath());
                case "json" -> ReportService.exportJson(currentReport, chosen.toPath());
                case "txt" -> ReportService.exportText(currentReport, chosen.toPath());
                default -> throw new IllegalArgumentException("Unsupported format: " + ext);
            }
            UiTheme.showInfo(this, "Export Complete", "Saved report to:\n" + chosen.getAbsolutePath());
        } catch (Exception ex) {
            UiTheme.showError(this, "Export failed: " + ex.getMessage());
        }
    }
}
