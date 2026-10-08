package school_management_system.com.school_management_system.grade;

import school_management_system.com.school_management_system.common.response.PageResponse;

public interface GradeService {

    GradeResponse create(GradeRequest request);

    GradeResponse getById(Long id);

    PageResponse<GradeResponse> getAll(int page, int size);

    GradeResponse update(Long id, GradeRequest request);

    void delete(Long id);
}
