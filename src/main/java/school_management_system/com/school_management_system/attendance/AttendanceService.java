package school_management_system.com.school_management_system.attendance;

import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;

import school_management_system.com.school_management_system.common.response.PageResponse;

public interface AttendanceService {

    @PreAuthorize("hasAnyRole('ADMIN', 'TEACHER')")
    AttendanceResponse create(AttendanceRequest request);

    @PreAuthorize("hasAnyRole('ADMIN', 'TEACHER')")
    List<AttendanceResponse> createBulk(BulkAttendanceRequest request);

    AttendanceResponse getById(Long id);

    PageResponse<AttendanceResponse> getAll(int page, int size);

    @PreAuthorize("hasAnyRole('ADMIN', 'TEACHER')")
    AttendanceResponse update(Long id, AttendanceRequest request);

    @PreAuthorize("hasRole('ADMIN')")
    void delete(Long id);

    @PreAuthorize("hasAnyRole('ADMIN', 'TEACHER')")
    List<AttendanceHistoryResponse> getHistory(Long id);
}
