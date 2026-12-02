package school_management_system.com.school_management_system.lifecycle;

import java.time.LocalDate;
import java.util.List;

import school_management_system.com.school_management_system.enrollment.EnrollmentStatus;
import school_management_system.com.school_management_system.student.StudentStatus;

public record StudentHistoryResponse(
        Long studentId,
        String studentNumber,
        StudentStatus status,
        List<StatusEntry> statusChanges,
        List<ClassRoomEntry> classRooms,
        List<EnrollmentEntry> enrollments) {

    public record StatusEntry(StudentStatus fromStatus, StudentStatus toStatus, LocalDate effectiveDate,
            String reason) {
    }

    /** startDateEstimated is true for rows created when history tracking began. */
    public record ClassRoomEntry(Long classRoomId, String classRoomName, LocalDate startDate, LocalDate endDate,
            String startReason, String endReason, boolean startDateEstimated) {
    }

    public record EnrollmentEntry(Long enrollmentId, String subject, String term, String academicYear,
            EnrollmentStatus status, LocalDate enrolledDate) {
    }
}
