package school_management_system.com.school_management_system.absence;

import java.time.LocalDate;
import java.time.LocalDateTime;

import lombok.Data;
import school_management_system.com.school_management_system.enrollment.StudentSummary;
import school_management_system.com.school_management_system.guardian.GuardianSummary;

@Data
public class AbsenceExcuseResponse {
    private Long id;
    private StudentSummary student;
    private GuardianSummary guardian;
    private LocalDate startDate;
    private LocalDate endDate;
    private String reason;
    private AbsenceExcuseStatus status;
    private String reviewNote;
    private Integer excusedAttendanceCount;
    private LocalDateTime createdAt;
    private LocalDateTime decidedAt;
}
