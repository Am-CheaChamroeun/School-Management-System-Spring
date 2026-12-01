package school_management_system.com.school_management_system.assignment;

import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;

import school_management_system.com.school_management_system.common.response.PageResponse;

public interface AssignmentProgressService {

    /** Published work of the subjects the student is taking, latest deadline first. */
    @PreAuthorize("hasAnyRole('ADMIN', 'STUDENT', 'PARENT')")
    PageResponse<StudentAssignmentResponse> getForStudent(Long studentId, int page, int size);

    /** Enrolled students who have handed nothing in; teachers see only their own classes. */
    @PreAuthorize("hasAnyRole('ADMIN', 'TEACHER')")
    List<MissingSubmissionResponse> getMissing(Long assignmentId);
}
