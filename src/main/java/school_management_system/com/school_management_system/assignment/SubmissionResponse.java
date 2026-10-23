package school_management_system.com.school_management_system.assignment;

import java.time.LocalDateTime;

import lombok.Data;
import school_management_system.com.school_management_system.enrollment.StudentSummary;

@Data
public class SubmissionResponse {
    private Long id;
    private Long assignmentId;
    private StudentSummary student;
    private String content;
    private LocalDateTime submittedAt;
    private SubmissionStatus status;
}
