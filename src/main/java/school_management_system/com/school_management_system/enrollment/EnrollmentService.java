package school_management_system.com.school_management_system.enrollment;

import org.springframework.security.access.prepost.PreAuthorize;

import school_management_system.com.school_management_system.common.response.PageResponse;

public interface EnrollmentService {

    @PreAuthorize("hasRole('ADMIN')")
    EnrollmentResponse create(EnrollmentRequest request);

    @PreAuthorize("hasRole('STUDENT')")
    EnrollmentResponse selfEnroll(SelfEnrollmentRequest request);

    EnrollmentResponse getById(Long id);

    PageResponse<EnrollmentResponse> getAll(int page, int size);

    @PreAuthorize("hasRole('ADMIN')")
    EnrollmentResponse update(Long id, EnrollmentRequest request);

    @PreAuthorize("hasRole('ADMIN')")
    void delete(Long id);
}
