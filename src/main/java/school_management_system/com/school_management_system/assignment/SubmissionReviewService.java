package school_management_system.com.school_management_system.assignment;

import org.springframework.security.access.prepost.PreAuthorize;

import school_management_system.com.school_management_system.common.response.PageResponse;

public interface SubmissionReviewService {

    /** The submission with earlier attempts and files. */
    SubmissionDetailResponse get(Long assignmentId, Long submissionId);

    @PreAuthorize("hasRole('STUDENT')")
    SubmissionDetailResponse getOwn(Long assignmentId);

    @PreAuthorize("hasAnyRole('ADMIN', 'STUDENT', 'PARENT')")
    PageResponse<SubmissionResponse> getForStudent(Long studentId, int page, int size);

    /** Gives feedback, and a score when the assignment is scored. */
    @PreAuthorize("hasAnyRole('ADMIN', 'TEACHER')")
    SubmissionResponse review(Long assignmentId, Long submissionId, ReviewRequest request);

    /** Asks the student for another attempt. */
    @PreAuthorize("hasAnyRole('ADMIN', 'TEACHER')")
    SubmissionResponse returnForResubmission(Long assignmentId, Long submissionId, ReturnRequest request);
}
