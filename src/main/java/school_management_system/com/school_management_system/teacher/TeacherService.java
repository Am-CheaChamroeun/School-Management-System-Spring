package school_management_system.com.school_management_system.teacher;

import school_management_system.com.school_management_system.common.response.PageResponse;

public interface TeacherService {

    TeacherResponse create(TeacherRequest request);

    TeacherResponse getById(Long id);

    PageResponse<TeacherResponse> getAll(int page, int size);

    TeacherResponse update(Long id, TeacherRequest request);

    void delete(Long id);
}
