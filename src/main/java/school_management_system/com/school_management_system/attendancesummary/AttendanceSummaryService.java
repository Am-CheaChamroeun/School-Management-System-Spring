package school_management_system.com.school_management_system.attendancesummary;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;

public interface AttendanceSummaryService {

    /** Defaults to the current term. Teachers other than the homeroom teacher see their own subjects. */
    StudentAttendanceSummary getSummary(Long studentId, LocalDate from, LocalDate to);

    AttendanceCalendar getCalendar(Long studentId, YearMonth month);

    /** Students at or over a threshold; teachers see their homeroom. */
    @PreAuthorize("hasAnyRole('ADMIN', 'TEACHER')")
    List<AtRiskStudent> getAtRisk(Long termId);

    @PreAuthorize("hasAnyRole('ADMIN', 'TEACHER')")
    byte[] exportClassRoom(Long classRoomId, LocalDate from, LocalDate to);
}
