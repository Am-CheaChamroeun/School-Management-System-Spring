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

    /** Students and parents only ever receive published grades, whatever status is asked for. */
    PageResponse<GradeResponse> getAll(GradeStatus status, int page, int size);

    @PreAuthorize("hasAnyRole('ADMIN', 'TEACHER')")
    GradeResponse update(Long id, GradeRequest request);

    @PreAuthorize("hasRole('ADMIN')")
    void delete(Long id);

    @PreAuthorize("hasAnyRole('ADMIN', 'TEACHER')")
    List<GradeResponse> submit(GradeIdsRequest request);

    @PreAuthorize("hasRole('ADMIN')")
    List<GradeResponse> publish(GradeIdsRequest request);

    @PreAuthorize("hasRole('ADMIN')")
    List<GradeResponse> returnForCorrection(GradeIdsRequest request);

    @PreAuthorize("hasRole('ADMIN')")
    List<GradeResponse> lock(GradeIdsRequest request);

    @PreAuthorize("hasRole('ADMIN')")
    List<GradeResponse> unlock(GradeIdsRequest request);

    @PreAuthorize("hasAnyRole('ADMIN', 'TEACHER')")
    List<GradeHistoryResponse> getHistory(Long id);
}
