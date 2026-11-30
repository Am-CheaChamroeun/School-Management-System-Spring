package school_management_system.com.school_management_system.attendancesummary;

import java.time.LocalDate;
import java.util.List;

import school_management_system.com.school_management_system.attendance.AttendanceStatus;

/** One month, listing only days that have lessons recorded or a holiday. */
public record AttendanceCalendar(Long studentId, String month, List<Day> days) {

    public record Day(LocalDate date, String holiday, List<Lesson> lessons) {
    }

    public record Lesson(Long attendanceId, Long subjectId, String subjectName, AttendanceStatus status) {
    }
}
