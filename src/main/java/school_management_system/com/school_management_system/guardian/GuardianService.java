package school_management_system.com.school_management_system.guardian;

import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;

import school_management_system.com.school_management_system.common.response.PageResponse;

public interface GuardianService {

    @PreAuthorize("hasRole('ADMIN')")
    GuardianResponse create(GuardianRequest request);

    @PreAuthorize("hasAnyRole('ADMIN', 'TEACHER')")
    GuardianResponse getById(Long id);

    @PreAuthorize("hasAnyRole('ADMIN', 'TEACHER')")
    PageResponse<GuardianResponse> getAll(int page, int size);

    @PreAuthorize("hasRole('ADMIN')")
    GuardianResponse update(Long id, GuardianRequest request);

    @PreAuthorize("hasRole('ADMIN')")
    void delete(Long id);

    @PreAuthorize("hasRole('ADMIN')")
    GuardianResponse assignStudents(Long guardianId, List<Long> studentIds);
}
