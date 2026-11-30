package school_management_system.com.school_management_system.grade;

import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;

import school_management_system.com.school_management_system.common.response.PageResponse;

public interface GradeService {

    @PreAuthorize("hasAnyRole('ADMIN', 'TEACHER')")
    GradeResponse create(GradeRequest request);

    @PreAuthorize("hasAnyRole('ADMIN', 'TEACHER')")
    List<GradeResponse> createBulk(BulkGradeRequest request);

    GradeResponse getById(Long id);

    PageResponse<GradeResponse> getAll(int page, int size);

    @PreAuthorize("hasAnyRole('ADMIN', 'TEACHER')")
    GradeResponse update(Long id, GradeRequest request);

    @PreAuthorize("hasRole('ADMIN')")
    void delete(Long id);
}
