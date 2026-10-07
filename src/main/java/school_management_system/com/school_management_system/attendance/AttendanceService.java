package school_management_system.com.school_management_system.attendance;

import school_management_system.com.school_management_system.common.response.PageResponse;

public interface AttendanceService {

    AttendanceResponse create(AttendanceRequest request);

    AttendanceResponse getById(Long id);

    PageResponse<AttendanceResponse> getAll(int page, int size);

    AttendanceResponse update(Long id, AttendanceRequest request);

    void delete(Long id);
}
