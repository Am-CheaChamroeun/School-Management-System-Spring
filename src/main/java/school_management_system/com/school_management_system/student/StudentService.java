package school_management_system.com.school_management_system.student;

import school_management_system.com.school_management_system.common.response.PageResponse;

public interface StudentService {

    StudentResponse create(StudentRequest request);

    StudentResponse getById(Long id);

    PageResponse<StudentResponse> getAll(int page, int size);

    StudentResponse update(Long id, StudentRequest request);

    void delete(Long id);
}
