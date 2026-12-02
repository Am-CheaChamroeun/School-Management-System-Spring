package school_management_system.com.school_management_system.dashboard;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import school_management_system.com.school_management_system.attendancesummary.AttendanceCounts;
import school_management_system.com.school_management_system.grade.GradeResponse;

/**
 * One child (or the signed-in student). termAttendance is empty when there is no
 * current term; nextPayment when nothing is owed.
 */
public record StudentOverview(
        Long studentId,
        String firstName,
        String lastName,
        String classRoomName,
        AttendanceCounts termAttendance,
        long assignmentsDue,
        long assignmentsOverdue,
        BigDecimal outstandingBalance,
        NextPayment nextPayment,
        List<GradeResponse> recentGrades,
        BigDecimal cumulativeGpa) {

    public record NextPayment(Long invoiceId, LocalDate dueDate, BigDecimal amount) {
    }
}
