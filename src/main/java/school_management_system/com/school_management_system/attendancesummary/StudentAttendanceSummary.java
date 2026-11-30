package school_management_system.com.school_management_system.attendancesummary;

import java.time.LocalDate;
import java.util.List;

public record StudentAttendanceSummary(
        Long studentId, LocalDate from, LocalDate to, AttendanceCounts totals, List<SubjectCounts> subjects) {

    public record SubjectCounts(Long subjectId, String subjectName, AttendanceCounts counts) {
    }
}
