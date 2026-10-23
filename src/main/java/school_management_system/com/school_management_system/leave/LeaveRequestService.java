package school_management_system.com.school_management_system.leave;

import org.springframework.security.access.prepost.PreAuthorize;

import school_management_system.com.school_management_system.common.response.PageResponse;

public interface LeaveRequestService {

    @PreAuthorize("hasAnyRole('STUDENT', 'TEACHER')")
    LeaveRequestResponse create(LeaveRequestRequest request);

    @PreAuthorize("hasAnyRole('STUDENT', 'TEACHER')")
    PageResponse<LeaveRequestResponse> getMine(int page, int size);

    @PreAuthorize("hasAnyRole('ADMIN', 'TEACHER')")
    PageResponse<LeaveRequestResponse> getAll(LeaveRequestStatus status, int page, int size);

    @PreAuthorize("hasAnyRole('STUDENT', 'TEACHER')")
    void cancel(Long id);

    @PreAuthorize("hasAnyRole('ADMIN', 'TEACHER')")
    LeaveRequestResponse approve(Long id, LeaveRequestDecisionRequest request);

    @PreAuthorize("hasAnyRole('ADMIN', 'TEACHER')")
    LeaveRequestResponse reject(Long id, LeaveRequestDecisionRequest request);
}
