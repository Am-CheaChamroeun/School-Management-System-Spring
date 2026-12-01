package school_management_system.com.school_management_system.timetable;

import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;

import school_management_system.com.school_management_system.common.response.PageResponse;

public interface TimetableService {

    @PreAuthorize("hasRole('ADMIN')")
    TimetableResponse create(TimetableRequest request);

    TimetableResponse getById(Long id);

    PageResponse<TimetableResponse> getAll(int page, int size);

    List<TimetableResponse> getByTeacherId(Long teacherId, boolean includeEnded);

    List<TimetableResponse> getByClassRoomId(Long classRoomId, boolean includeEnded);

    @PreAuthorize("hasRole('ADMIN')")
    TimetableResponse update(Long id, TimetableRequest request);

    @PreAuthorize("hasRole('ADMIN')")
    void delete(Long id);

    /** Sets the last date a slot is in force, keeping it as history. */
    @PreAuthorize("hasRole('ADMIN')")
    TimetableResponse end(Long id, EndTimetableRequest request);
}
