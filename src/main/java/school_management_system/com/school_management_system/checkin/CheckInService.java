package school_management_system.com.school_management_system.checkin;

import org.springframework.security.access.prepost.PreAuthorize;

import school_management_system.com.school_management_system.common.response.PageResponse;

public interface CheckInService {

    @PreAuthorize("hasAnyRole('STUDENT', 'TEACHER')")
    CheckInResponse checkIn(String ipAddress);

    @PreAuthorize("hasAnyRole('STUDENT', 'TEACHER')")
    CheckInResponse checkOut(String ipAddress);

    @PreAuthorize("hasAnyRole('STUDENT', 'TEACHER')")
    PageResponse<CheckInResponse> getMine(int page, int size);

    @PreAuthorize("hasRole('ADMIN')")
    PageResponse<CheckInResponse> getAll(int page, int size);
}
