package school_management_system.com.school_management_system.assignment;

import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.multipart.MultipartFile;

public interface AttachmentService {

    List<AttachmentResponse> getForAssignment(Long assignmentId);

    @PreAuthorize("hasAnyRole('ADMIN', 'TEACHER')")
    AttachmentResponse addToAssignment(Long assignmentId, MultipartFile file);

    AttachmentContent downloadFromAssignment(Long assignmentId, Long attachmentId);

    @PreAuthorize("hasAnyRole('ADMIN', 'TEACHER')")
    void removeFromAssignment(Long assignmentId, Long attachmentId);

    /** Students add files to their own work while it awaits review. */
    @PreAuthorize("hasRole('STUDENT')")
    AttachmentResponse addToSubmission(Long assignmentId, Long submissionId, MultipartFile file);

    AttachmentContent downloadFromSubmission(Long assignmentId, Long submissionId, Long attachmentId);

    @PreAuthorize("hasRole('STUDENT')")
    void removeFromSubmission(Long assignmentId, Long submissionId, Long attachmentId);
}
