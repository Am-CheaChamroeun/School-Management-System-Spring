package school_management_system.com.school_management_system.leave;

import java.time.LocalDate;
import java.time.LocalDateTime;

import lombok.Data;
import school_management_system.com.school_management_system.enrollment.StudentSummary;
import school_management_system.com.school_management_system.subject.TeacherSummary;
import school_management_system.com.school_management_system.user.Role;

@Data
public class LeaveRequestResponse {
    private Long id;
    private Role requesterRole;
    private StudentSummary student;
    private TeacherSummary teacher;
    private LocalDate startDate;
    private LocalDate endDate;
    private String reason;
    private LeaveRequestStatus status;
    private String reviewNote;
    private LocalDateTime createdAt;
    private LocalDateTime decidedAt;
}
