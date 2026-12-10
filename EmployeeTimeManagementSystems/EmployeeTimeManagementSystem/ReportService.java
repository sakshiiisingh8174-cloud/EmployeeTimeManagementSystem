import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Generates filtered time-tracking and time-off reports and exports them
 * to CSV, HTML (print-ready with SVG chart), JSON, and plain text.
 */
final class ReportService {

    static class EmployeeSummary {
        final int empId;
        final String name;
        final String department;
        double totalHours;
        int logCount;
        int approvedLeaveDays;
        int pendingRequests;

        EmployeeSummary(int empId, String name, String department) {
            this.empId = empId;
            this.name = name;
            this.department = department;
        }

        double avgHours() {
            return logCount == 0 ? 0.0 : totalHours / logCount;
        }
    }

    static class ReportData {
        final LocalDate from;
        final LocalDate to;
        final Employee filterEmployee;
        final List<WorkLog> logs;
        final List<TimeOffRequest> requests;
        final List<EmployeeSummary> summaries;
        final Map<Integer, String> employeeNames;
        final double totalHours;
        final int totalLogs;
        final int totalApprovedLeaveDays;

        ReportData(LocalDate from, LocalDate to, Employee filterEmployee,
                   List<WorkLog> logs, List<TimeOffRequest> requests,
                   List<EmployeeSummary> summaries, Map<Integer, String> employeeNames) {
            this.from = from;
            this.to = to;
            this.filterEmployee = filterEmployee;
            this.logs = logs;
            this.requests = requests;
            this.summaries = summaries;
            this.employeeNames = employeeNames;
            double h = 0.0;
            int leave = 0;
            for (EmployeeSummary s : summaries) {
                h += s.totalHours;
                leave += s.approvedLeaveDays;
            }
            this.totalHours = h;
            this.totalLogs = logs.size();
            this.totalApprovedLeaveDays = leave;
        }
    }

    private ReportService() {}

    static ReportData build(DataStore store, Integer empId, LocalDate from, LocalDate to) {
        if (to.isBefore(from)) {
            throw new IllegalArgumentException("'To' date cannot be before 'From' date.");
        }
        Employee filterEmp = (empId == null || empId == 0) ? null : store.findEmployee(empId);
        if (empId != null && empId != 0 && filterEmp == null) {
            throw new IllegalArgumentException("Employee not found.");
        }

        Map<Integer, String> names = new LinkedHashMap<>();
        Map<Integer, EmployeeSummary> summaryMap = new LinkedHashMap<>();
        for (Employee e : store.employees) {
            names.put(e.getId(), e.getName());
            if (filterEmp == null || e.getId() == filterEmp.getId()) {
                summaryMap.put(e.getId(), new EmployeeSummary(e.getId(), e.getName(), e.getDepartment()));
            }
        }

        List<WorkLog> filteredLogs = new ArrayList<>();
        for (WorkLog w : store.logs) {
            if (filterEmp != null && w.getEmpId() != filterEmp.getId()) continue;
            if (w.getDate().isBefore(from) || w.getDate().isAfter(to)) continue;
            filteredLogs.add(w);
            EmployeeSummary s = summaryMap.get(w.getEmpId());
            if (s != null) {
                s.totalHours += w.hours();
                s.logCount++;
            }
        }
        filteredLogs.sort(Comparator.comparing(WorkLog::getDate).thenComparing(WorkLog::getStart));

        List<TimeOffRequest> filteredRequests = new ArrayList<>();
        for (TimeOffRequest r : store.requests) {
            if (filterEmp != null && r.getEmpId() != filterEmp.getId()) continue;
            if (!r.overlaps(from, to)) continue;
            filteredRequests.add(r);
            EmployeeSummary s = summaryMap.get(r.getEmpId());
            if (s != null) {
                if (r.getStatus() == TimeOffRequest.Status.APPROVED) {
                    LocalDate overlapStart = r.getFrom().isBefore(from) ? from : r.getFrom();
                    LocalDate overlapEnd = r.getTo().isAfter(to) ? to : r.getTo();
                    s.approvedLeaveDays += (int) java.time.temporal.ChronoUnit.DAYS.between(overlapStart, overlapEnd) + 1;
                } else if (r.getStatus() == TimeOffRequest.Status.PENDING) {
                    s.pendingRequests++;
                }
            }
        }

        return new ReportData(from, to, filterEmp, filteredLogs, filteredRequests,
                new ArrayList<>(summaryMap.values()), names);
    }

    static void exportCsv(ReportData data, Path path) throws IOException {
        StringBuilder sb = new StringBuilder();
        sb.append("Report Period,").append(csv(data.from + " to " + data.to))
          .append(",Scope,").append(csv(data.filterEmployee == null ? "All Employees" : data.filterEmployee.getName()))
          .append('\n').append('\n');

        sb.append("EMPLOYEE SUMMARY\n");
        sb.append("Employee ID,Employee Name,Department,Shifts Logged,Total Hours,Avg Hours/Shift,Approved Leave Days,Pending Requests\n");
        for (EmployeeSummary s : data.summaries) {
            sb.append(s.empId).append(',')
              .append(csv(s.name)).append(',')
              .append(csv(s.department)).append(',')
              .append(s.logCount).append(',')
              .append(fmt(s.totalHours)).append(',')
              .append(fmt(s.avgHours())).append(',')
              .append(s.approvedLeaveDays).append(',')
              .append(s.pendingRequests).append('\n');
        }

        sb.append("\nWORK LOGS\n");
        sb.append("Log ID,Employee,Date,Clock In,Clock Out,Hours,Notes\n");
        for (WorkLog w : data.logs) {
            sb.append(w.getId()).append(',')
              .append(csv(data.employeeNames.getOrDefault(w.getEmpId(), "Unknown"))).append(',')
              .append(w.getDate()).append(',')
              .append(w.getStart()).append(',')
              .append(w.getEnd()).append(',')
              .append(fmt(w.hours())).append(',')
              .append(csv(w.getNotes())).append('\n');
        }

        sb.append("\nTIME OFF REQUESTS\n");
        sb.append("Request ID,Employee,From,To,Days,Status,Reason,Reviewed By\n");
        for (TimeOffRequest r : data.requests) {
            sb.append(r.getId()).append(',')
              .append(csv(data.employeeNames.getOrDefault(r.getEmpId(), "Unknown"))).append(',')
              .append(r.getFrom()).append(',')
              .append(r.getTo()).append(',')
              .append(r.days()).append(',')
              .append(r.getStatus()).append(',')
              .append(csv(r.getReason())).append(',')
              .append(csv(r.getReviewedBy())).append('\n');
        }

        Files.writeString(path, sb.toString(), StandardCharsets.UTF_8);
    }

    static void exportJson(ReportData data, Path path) throws IOException {
        StringBuilder sb = new StringBuilder();
        sb.append("{\n");
        sb.append("  \"generatedAt\": ").append(jsonStr(LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME))).append(",\n");
        sb.append("  \"from\": ").append(jsonStr(data.from.toString())).append(",\n");
        sb.append("  \"to\": ").append(jsonStr(data.to.toString())).append(",\n");
        sb.append("  \"scope\": ").append(jsonStr(data.filterEmployee == null ? "All Employees" : data.filterEmployee.getName())).append(",\n");
        sb.append("  \"totals\": {\n");
        sb.append("    \"hours\": ").append(fmt(data.totalHours)).append(",\n");
        sb.append("    \"workLogs\": ").append(data.totalLogs).append(",\n");
        sb.append("    \"approvedLeaveDays\": ").append(data.totalApprovedLeaveDays).append("\n");
        sb.append("  },\n");

        sb.append("  \"summaries\": [\n");
        for (int i = 0; i < data.summaries.size(); i++) {
            EmployeeSummary s = data.summaries.get(i);
            sb.append("    {")
              .append("\"employeeId\": ").append(s.empId).append(", ")
              .append("\"name\": ").append(jsonStr(s.name)).append(", ")
              .append("\"department\": ").append(jsonStr(s.department)).append(", ")
              .append("\"shiftsLogged\": ").append(s.logCount).append(", ")
              .append("\"totalHours\": ").append(fmt(s.totalHours)).append(", ")
              .append("\"avgHours\": ").append(fmt(s.avgHours())).append(", ")
              .append("\"approvedLeaveDays\": ").append(s.approvedLeaveDays).append(", ")
              .append("\"pendingRequests\": ").append(s.pendingRequests)
              .append("}").append(i + 1 < data.summaries.size() ? "," : "").append("\n");
        }
        sb.append("  ],\n");

        sb.append("  \"workLogs\": [\n");
        for (int i = 0; i < data.logs.size(); i++) {
            WorkLog w = data.logs.get(i);
            sb.append("    {")
              .append("\"id\": ").append(w.getId()).append(", ")
              .append("\"employee\": ").append(jsonStr(data.employeeNames.getOrDefault(w.getEmpId(), "Unknown"))).append(", ")
              .append("\"date\": ").append(jsonStr(w.getDate().toString())).append(", ")
              .append("\"start\": ").append(jsonStr(w.getStart().toString())).append(", ")
              .append("\"end\": ").append(jsonStr(w.getEnd().toString())).append(", ")
              .append("\"hours\": ").append(fmt(w.hours())).append(", ")
              .append("\"notes\": ").append(jsonStr(w.getNotes()))
              .append("}").append(i + 1 < data.logs.size() ? "," : "").append("\n");
        }
        sb.append("  ],\n");

        sb.append("  \"timeOffRequests\": [\n");
        for (int i = 0; i < data.requests.size(); i++) {
            TimeOffRequest r = data.requests.get(i);
            sb.append("    {")
              .append("\"id\": ").append(r.getId()).append(", ")
              .append("\"employee\": ").append(jsonStr(data.employeeNames.getOrDefault(r.getEmpId(), "Unknown"))).append(", ")
              .append("\"from\": ").append(jsonStr(r.getFrom().toString())).append(", ")
              .append("\"to\": ").append(jsonStr(r.getTo().toString())).append(", ")
              .append("\"days\": ").append(r.days()).append(", ")
              .append("\"status\": ").append(jsonStr(r.getStatus().name())).append(", ")
              .append("\"reason\": ").append(jsonStr(r.getReason()))
              .append("}").append(i + 1 < data.requests.size() ? "," : "").append("\n");
        }
        sb.append("  ]\n");
        sb.append("}\n");

        Files.writeString(path, sb.toString(), StandardCharsets.UTF_8);
    }

    static void exportHtml(ReportData data, Path path) throws IOException {
        String scope = data.filterEmployee == null ? "All Employees" : data.filterEmployee.getName();
        StringBuilder sb = new StringBuilder();
        sb.append("""
            <!DOCTYPE html>
            <html lang="en">
            <head>
            <meta charset="UTF-8">
            <title>Employee Time Report</title>
            <style>
              body { font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif; color: #1e293b; margin: 32px auto; max-width: 960px; padding: 0 16px; line-height: 1.45; }
              h1 { margin: 0 0 4px 0; font-size: 22px; }
              .meta { color: #64748b; font-size: 13px; margin-bottom: 20px; }
              .kpis { display: grid; grid-template-columns: repeat(3, 1fr); gap: 12px; margin-bottom: 24px; }
              .kpi { border: 1px solid #cbd5e1; border-radius: 6px; padding: 12px 14px; background: #f8fafc; }
              .kpi-label { font-size: 12px; color: #64748b; text-transform: uppercase; letter-spacing: 0.04em; }
              .kpi-val { font-size: 22px; font-weight: 700; margin-top: 4px; }
              h2 { font-size: 16px; margin: 24px 0 8px 0; border-bottom: 1px solid #e2e8f0; padding-bottom: 4px; }
              table { width: 100%; border-collapse: collapse; font-size: 13px; margin-bottom: 16px; }
              th, td { border: 1px solid #e2e8f0; padding: 7px 10px; text-align: left; }
              th { background: #f1f5f9; font-weight: 600; }
              .num { text-align: right; font-variant-numeric: tabular-nums; }
              .badge { display: inline-block; padding: 2px 7px; border-radius: 4px; font-size: 11px; font-weight: 600; }
              .APPROVED { background: #dcfce7; color: #166534; }
              .PENDING { background: #fef9c3; color: #854d0e; }
              .DENIED { background: #fee2e2; color: #991b1b; }
              .chart-box { border: 1px solid #e2e8f0; border-radius: 6px; padding: 12px; background: #ffffff; }
              @media print { body { margin: 12px; } }
            </style>
            </head>
            <body>
            """);
        sb.append("<h1>Employee Time &amp; Attendance Report</h1>\n");
        sb.append("<div class=\"meta\">Scope: ").append(escHtml(scope))
          .append(" &middot; Period: ").append(data.from).append(" to ").append(data.to)
          .append(" &middot; Generated: ").append(LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")))
          .append("</div>\n");

        sb.append("<div class=\"kpis\">\n")
          .append("<div class=\"kpi\"><div class=\"kpi-label\">Total Hours</div><div class=\"kpi-val\">").append(fmt(data.totalHours)).append(" h</div></div>\n")
          .append("<div class=\"kpi\"><div class=\"kpi-label\">Work Logs</div><div class=\"kpi-val\">").append(data.totalLogs).append("</div></div>\n")
          .append("<div class=\"kpi\"><div class=\"kpi-label\">Approved Leave</div><div class=\"kpi-val\">").append(data.totalApprovedLeaveDays).append(" d</div></div>\n")
          .append("</div>\n");

        sb.append("<h2>Hours Worked by Employee</h2>\n<div class=\"chart-box\">\n");
        appendSvgBarChart(sb, data.summaries);
        sb.append("</div>\n");

        sb.append("<h2>Employee Summary</h2>\n<table><thead><tr><th>Employee</th><th>Department</th><th class=\"num\">Shifts</th><th class=\"num\">Total Hours</th><th class=\"num\">Avg / Shift</th><th class=\"num\">Approved Leave (d)</th></tr></thead><tbody>\n");
        for (EmployeeSummary s : data.summaries) {
            sb.append("<tr><td>").append(escHtml(s.name)).append("</td><td>").append(escHtml(s.department))
              .append("</td><td class=\"num\">").append(s.logCount)
              .append("</td><td class=\"num\">").append(fmt(s.totalHours))
              .append("</td><td class=\"num\">").append(fmt(s.avgHours()))
              .append("</td><td class=\"num\">").append(s.approvedLeaveDays).append("</td></tr>\n");
        }
        sb.append("</tbody></table>\n");

        sb.append("<h2>Work Logs</h2>\n");
        if (data.logs.isEmpty()) {
            sb.append("<p class=\"meta\">No work logs recorded in this range.</p>\n");
        } else {
            sb.append("<table><thead><tr><th>Date</th><th>Employee</th><th>In</th><th>Out</th><th class=\"num\">Hours</th><th>Notes</th></tr></thead><tbody>\n");
            for (WorkLog w : data.logs) {
                sb.append("<tr><td>").append(w.getDate())
                  .append("</td><td>").append(escHtml(data.employeeNames.getOrDefault(w.getEmpId(), "Unknown")))
                  .append("</td><td>").append(w.getStart())
                  .append("</td><td>").append(w.getEnd())
                  .append("</td><td class=\"num\">").append(fmt(w.hours()))
                  .append("</td><td>").append(escHtml(w.getNotes())).append("</td></tr>\n");
            }
            sb.append("</tbody></table>\n");
        }

        sb.append("<h2>Time Off Requests</h2>\n");
        if (data.requests.isEmpty()) {
            sb.append("<p class=\"meta\">No time off requests overlapping this range.</p>\n");
        } else {
            sb.append("<table><thead><tr><th>ID</th><th>Employee</th><th>From</th><th>To</th><th class=\"num\">Days</th><th>Status</th><th>Reason</th></tr></thead><tbody>\n");
            for (TimeOffRequest r : data.requests) {
                sb.append("<tr><td>#").append(r.getId())
                  .append("</td><td>").append(escHtml(data.employeeNames.getOrDefault(r.getEmpId(), "Unknown")))
                  .append("</td><td>").append(r.getFrom())
                  .append("</td><td>").append(r.getTo())
                  .append("</td><td class=\"num\">").append(r.days())
                  .append("</td><td><span class=\"badge ").append(r.getStatus()).append("\">").append(r.getStatus()).append("</span>")
                  .append("</td><td>").append(escHtml(r.getReason())).append("</td></tr>\n");
            }
            sb.append("</tbody></table>\n");
        }

        sb.append("</body></html>\n");
        Files.writeString(path, sb.toString(), StandardCharsets.UTF_8);
    }

    private static void appendSvgBarChart(StringBuilder sb, List<EmployeeSummary> summaries) {
        if (summaries.isEmpty()) {
            sb.append("<p class=\"meta\">No data to chart.</p>");
            return;
        }
        double maxHours = 1.0;
        for (EmployeeSummary s : summaries) maxHours = Math.max(maxHours, s.totalHours);

        int rowH = 30;
        int height = summaries.size() * rowH + 20;
        int width = 760;
        int labelW = 160;
        int maxBarW = 480;

        sb.append("<svg viewBox=\"0 0 ").append(width).append(' ').append(height)
          .append("\" width=\"100%\" height=\"").append(height).append("\" xmlns=\"http://www.w3.org/2000/svg\">\n");
        for (int i = 0; i < summaries.size(); i++) {
            EmployeeSummary s = summaries.get(i);
            int y = 10 + i * rowH;
            int barW = (int) Math.round((s.totalHours / maxHours) * maxBarW);
            sb.append("<text x=\"4\" y=\"").append(y + 18).append("\" font-size=\"12\" fill=\"#334155\">")
              .append(escHtml(s.name)).append("</text>\n");
            sb.append("<rect x=\"").append(labelW).append("\" y=\"").append(y + 4)
              .append("\" width=\"").append(Math.max(2, barW)).append("\" height=\"18\" rx=\"3\" fill=\"#1d4ed8\"/>\n");
            sb.append("<text x=\"").append(labelW + Math.max(2, barW) + 8).append("\" y=\"").append(y + 17)
              .append("\" font-size=\"12\" fill=\"#1e293b\">").append(fmt(s.totalHours)).append(" h</text>\n");
        }
        sb.append("</svg>\n");
    }

    static void exportText(ReportData data, Path path) throws IOException {
        Files.writeString(path, formatText(data), StandardCharsets.UTF_8);
    }

    static String formatText(ReportData data) {
        StringBuilder sb = new StringBuilder();
        String scope = data.filterEmployee == null ? "All Employees" : data.filterEmployee.getName();
        sb.append("=== Employee Time Report (").append(data.from).append(" to ").append(data.to).append(") ===\n");
        sb.append("Scope: ").append(scope).append(" | Total Hours: ").append(fmt(data.totalHours))
          .append(" | Logs: ").append(data.totalLogs)
          .append(" | Approved Leave Days: ").append(data.totalApprovedLeaveDays).append("\n\n");

        sb.append("--- Summary ---\n");
        sb.append(String.format(Locale.ROOT, "%-18s %-12s %-7s %-8s %-8s %s%n",
                "Employee", "Department", "Shifts", "Hours", "Avg", "Approved Leave"));
        for (EmployeeSummary s : data.summaries) {
            sb.append(String.format(Locale.ROOT, "%-18s %-12s %-7d %-8s %-8s %d d%n",
                    s.name, s.department, s.logCount, fmt(s.totalHours), fmt(s.avgHours()), s.approvedLeaveDays));
        }

        sb.append("\n--- Work Logs ---\n");
        if (data.logs.isEmpty()) {
            sb.append("(no logs in this range)\n");
        } else {
            sb.append(String.format(Locale.ROOT, "%-18s %-12s %-6s %-6s %-7s %s%n",
                    "Employee", "Date", "In", "Out", "Hours", "Notes"));
            for (WorkLog w : data.logs) {
                sb.append(String.format(Locale.ROOT, "%-18s %-12s %-6s %-6s %-7s %s%n",
                        data.employeeNames.getOrDefault(w.getEmpId(), "Unknown"),
                        w.getDate(), w.getStart(), w.getEnd(), fmt(w.hours()), w.getNotes()));
            }
        }

        sb.append("\n--- Time Off Requests ---\n");
        if (data.requests.isEmpty()) {
            sb.append("(no time off in this range)\n");
        } else {
            sb.append(String.format(Locale.ROOT, "%-4s %-18s %-12s %-12s %-5s %-9s %s%n",
                    "ID", "Employee", "From", "To", "Days", "Status", "Reason"));
            for (TimeOffRequest r : data.requests) {
                sb.append(String.format(Locale.ROOT, "%-4d %-18s %-12s %-12s %-5d %-9s %s%n",
                        r.getId(), data.employeeNames.getOrDefault(r.getEmpId(), "Unknown"),
                        r.getFrom(), r.getTo(), r.days(), r.getStatus(), r.getReason()));
            }
        }
        return sb.toString();
    }

    private static String fmt(double v) {
        return String.format(Locale.ROOT, "%.2f", v);
    }

    private static String csv(String s) {
        if (s == null) return "";
        if (s.contains(",") || s.contains("\"") || s.contains("\n") || s.contains("\r")) {
            return "\"" + s.replace("\"", "\"\"") + "\"";
        }
        return s;
    }

    private static String jsonStr(String s) {
        if (s == null) return "null";
        StringBuilder out = new StringBuilder("\"");
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"' -> out.append("\\\"");
                case '\\' -> out.append("\\\\");
                case '\b' -> out.append("\\b");
                case '\f' -> out.append("\\f");
                case '\n' -> out.append("\\n");
                case '\r' -> out.append("\\r");
                case '\t' -> out.append("\\t");
                default -> {
                    if (c < 0x20) out.append(String.format(Locale.ROOT, "\\u%04x", (int) c));
                    else out.append(c);
                }
            }
        }
        return out.append('"').toString();
    }

    private static String escHtml(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }
}
