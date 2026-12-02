package school_management_system.com.school_management_system.attendancecorrection;

import java.time.LocalDate;
import java.time.LocalDateTime;

import school_management_system.com.school_management_system.attendance.AttendanceStatus;
import school_management_system.com.school_management_system.student.Student;

public record CorrectionResponse(
        Long id,
        Long attendanceId,
        Long studentId,
        String studentName,
        String subjectName,
        LocalDate attendanceDate,
        AttendanceStatus statusAtRequest,
        AttendanceStatus requestedStatus,
        String reason,
        CorrectionStatus status,
        Long requestedByUserId,
        LocalDateTime createdAt,
        Long reviewedByUserId,
        String reviewNote,
        LocalDateTime decidedAt) {

    static CorrectionResponse from(AttendanceCorrection correction) {
        Student student = correction.getEnrollment().getStudent();
        return new CorrectionResponse(correction.getId(), correction.getAttendanceId(), student.getId(),
                student.getFirstName() + " " + student.getLastName(),
                correction.getEnrollment().getSubject().getName(), correction.getAttendanceDate(),
                correction.getStatusAtRequest(), correction.getRequestedStatus(), correction.getReason(),
                correction.getStatus(), correction.getRequestedBy(), correction.getCreatedAt(),
                correction.getReviewedBy(), correction.getReviewNote(), correction.getDecidedAt());
    }
}
