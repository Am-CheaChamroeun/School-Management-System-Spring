package school_management_system.com.school_management_system.assignment;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import school_management_system.com.school_management_system.teacher.SubjectSummary;

/** {@code dueDate} is the new deadline when the work was returned with one. */
public record StudentAssignmentResponse(
        Long assignmentId,
        String title,
        SubjectSummary subject,
        LocalDate dueDate,
        BigDecimal maxScore,
        ProgressState state,
        Long submissionId,
        LocalDateTime submittedAt,
        BigDecimal score) {
}
