package school_management_system.com.school_management_system.assignment;

import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;

public interface SubmissionService {

    @PreAuthorize("hasRole('STUDENT')")
    SubmissionResponse submit(Long assignmentId, SubmissionRequest request);

    @PreAuthorize("hasAnyRole('ADMIN', 'TEACHER')")
    List<SubmissionResponse> getForAssignment(Long assignmentId);
}
