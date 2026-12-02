package school_management_system.com.school_management_system.assignment;

import org.springframework.security.access.prepost.PreAuthorize;

import school_management_system.com.school_management_system.common.response.PageResponse;

public interface AssignmentService {

    @PreAuthorize("hasAnyRole('ADMIN', 'TEACHER')")
    AssignmentResponse create(AssignmentRequest request);

    AssignmentResponse getById(Long id);

    PageResponse<AssignmentResponse> getAll(int page, int size);

    @PreAuthorize("hasAnyRole('ADMIN', 'TEACHER')")
    AssignmentResponse update(Long id, AssignmentRequest request);

    /** Makes a draft visible to students and tells them. */
    @PreAuthorize("hasAnyRole('ADMIN', 'TEACHER')")
    AssignmentResponse publish(Long id);

    @PreAuthorize("hasRole('ADMIN')")
    void delete(Long id);
}
