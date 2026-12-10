import java.time.LocalDate;
import java.time.LocalTime;

class WorkLog implements java.io.Serializable {
    private static final long serialVersionUID = 1L;
    private int id;
    private final int empId;
    private final LocalDate date;
    private LocalTime start;
    private LocalTime end;
    private String notes;

    WorkLog(int empId, LocalDate date, LocalTime start, LocalTime end) {
        this(0, empId, date, start, end, "");
    }

    WorkLog(int id, int empId, LocalDate date, LocalTime start, LocalTime end, String notes) {
        this.id = id;
        this.empId = empId;
        this.date = date;
        this.start = start;
        this.end = end;
        this.notes = notes == null ? "" : notes.trim();
    }

    int getId() { return id; }
    void setId(int id) { this.id = id; }
    int getEmpId() { return empId; }
    LocalDate getDate() { return date; }
    LocalTime getStart() { return start; }
    LocalTime getEnd() { return end; }
    String getNotes() { return notes == null ? "" : notes; }
    double hours() { return java.time.Duration.between(start, end).toMinutes() / 60.0; }

    void correct(LocalTime start, LocalTime end) {
        this.start = start;
        this.end = end;
    }

    void correct(LocalTime start, LocalTime end, String notes) {
        this.start = start;
        this.end = end;
        this.notes = notes == null ? "" : notes.trim();
    }
}
