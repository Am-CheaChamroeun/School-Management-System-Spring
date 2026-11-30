package school_management_system.com.school_management_system.subject;

import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;

import school_management_system.com.school_management_system.common.response.PageResponse;

public interface SubjectService {

    @PreAuthorize("hasRole('ADMIN')")
    SubjectResponse create(SubjectRequest request);

    SubjectResponse getById(Long id);

    PageResponse<SubjectResponse> getAll(int page, int size);

    @PreAuthorize("hasRole('STUDENT')")
    List<SubjectResponse> getAvailableForCurrentStudent();

    @PreAuthorize("hasRole('ADMIN')")
    SubjectResponse update(Long id, SubjectRequest request);

    @PreAuthorize("hasRole('ADMIN')")
    void delete(Long id);
}
