package school_management_system.com.school_management_system.assignment;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record AttemptResponse(
        int attempt, String content, LocalDateTime submittedAt, SubmissionStatus status,
        BigDecimal score, String feedback, LocalDateTime reviewedAt) {

    static AttemptResponse from(SubmissionAttempt attempt) {
        return new AttemptResponse(attempt.getAttempt(), attempt.getContent(), attempt.getSubmittedAt(),
                attempt.getStatus(), attempt.getScore(), attempt.getFeedback(), attempt.getReviewedAt());
    }
}
