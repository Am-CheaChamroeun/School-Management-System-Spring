package school_management_system.com.school_management_system.assignment;

import java.util.List;

public record SubmissionDetailResponse(
        SubmissionResponse submission,
        List<AttemptResponse> previousAttempts,
        List<AttachmentResponse> attachments) {
}
