package school_management_system.com.school_management_system.checkin;

import java.time.LocalDateTime;

import lombok.Data;
import school_management_system.com.school_management_system.enrollment.StudentSummary;
import school_management_system.com.school_management_system.subject.TeacherSummary;
import school_management_system.com.school_management_system.user.Role;

@Data
public class CheckInResponse {
    private Long id;
    private Role requesterRole;
    private StudentSummary student;
    private TeacherSummary teacher;
    private LocalDateTime checkInTime;
    private String checkInIpAddress;
    private LocalDateTime checkOutTime;
    private String checkOutIpAddress;
}
