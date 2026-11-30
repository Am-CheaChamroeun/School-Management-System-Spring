package school_management_system.com.school_management_system.attendancepolicy;

import org.springframework.security.access.prepost.PreAuthorize;

public interface AttendancePolicyService {

    @PreAuthorize("hasAnyRole('ADMIN', 'TEACHER')")
    AttendancePolicyResponse get();

    @PreAuthorize("hasRole('ADMIN')")
    AttendancePolicyResponse update(AttendancePolicyRequest request);
}
