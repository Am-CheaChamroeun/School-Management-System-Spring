package school_management_system.com.school_management_system.timetable;

import java.util.List;

import school_management_system.com.school_management_system.common.response.PageResponse;

public interface TimetableService {

    TimetableResponse create(TimetableRequest request);

    TimetableResponse getById(Long id);

    PageResponse<TimetableResponse> getAll(int page, int size);

    List<TimetableResponse> getByTeacherId(Long teacherId);

    List<TimetableResponse> getByClassRoomId(Long classRoomId);

    TimetableResponse update(Long id, TimetableRequest request);

    void delete(Long id);
}
