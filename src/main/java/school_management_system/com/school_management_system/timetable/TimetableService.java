package school_management_system.com.school_management_system.timetable;

import school_management_system.com.school_management_system.common.response.PageResponse;

public interface TimetableService {

    TimetableResponse create(TimetableRequest request);

    TimetableResponse getById(Long id);

    PageResponse<TimetableResponse> getAll(int page, int size);

    TimetableResponse update(Long id, TimetableRequest request);

    void delete(Long id);
}
