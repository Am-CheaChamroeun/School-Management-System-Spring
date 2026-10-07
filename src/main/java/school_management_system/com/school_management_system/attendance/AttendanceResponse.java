package school_management_system.com.school_management_system.attendance;

import java.time.LocalDate;

import lombok.Data;
import school_management_system.com.school_management_system.enrollment.StudentSummary;
import school_management_system.com.school_management_system.teacher.SubjectSummary;

@Data
public class AttendanceResponse {
    private Long id;
    private Long enrollmentId;
    private StudentSummary student;
    private SubjectSummary subject;
    private LocalDate attendanceDate;
    private AttendanceStatus status;
}
