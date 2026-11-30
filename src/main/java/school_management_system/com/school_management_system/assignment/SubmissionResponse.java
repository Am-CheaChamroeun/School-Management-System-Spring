package school_management_system.com.school_management_system.assignment;

import java.time.LocalDate;
import java.math.BigDecimal;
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
    private ReviewState reviewState;
    private int attempt;
    private BigDecimal score;
    private String feedback;
    private LocalDateTime reviewedAt;
    private LocalDate resubmitBy;
}
