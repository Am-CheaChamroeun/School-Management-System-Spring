package school_management_system.com.school_management_system.enrollment;

import school_management_system.com.school_management_system.common.response.PageResponse;

public interface EnrollmentService {

    EnrollmentResponse create(EnrollmentRequest request);

    EnrollmentResponse getById(Long id);

    PageResponse<EnrollmentResponse> getAll(int page, int size);

    EnrollmentResponse update(Long id, EnrollmentRequest request);

    void delete(Long id);
}
