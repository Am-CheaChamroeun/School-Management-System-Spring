package school_management_system.com.school_management_system.subject;

import school_management_system.com.school_management_system.common.response.PageResponse;

public interface SubjectService {

    SubjectResponse create(SubjectRequest request);

    SubjectResponse getById(Long id);

    PageResponse<SubjectResponse> getAll(int page, int size);

    SubjectResponse update(Long id, SubjectRequest request);

    void delete(Long id);
}
