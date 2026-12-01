package school_management_system.com.school_management_system.auth;

import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;

import school_management_system.com.school_management_system.common.response.PageResponse;
import school_management_system.com.school_management_system.user.Role;

public interface AccountAdminService {

    @PreAuthorize("hasRole('ADMIN')")
    PageResponse<AccountResponse> search(Role role, Boolean suspended, String email, int page, int size);

    /** Stops sign-in and ends every session until an administrator lifts it. */
    @PreAuthorize("hasRole('ADMIN')")
    AccountResponse suspend(Long userId, SuspendAccountRequest request);

    @PreAuthorize("hasRole('ADMIN')")
    AccountResponse reactivate(Long userId);

    @PreAuthorize("hasRole('ADMIN')")
    List<SessionResponse> getSessions(Long userId);

    @PreAuthorize("hasRole('ADMIN')")
    void signOutEverywhere(Long userId);

    /** Voids the password, ends every session and emails the owner a one-time reset token. */
    @PreAuthorize("hasRole('ADMIN')")
    void resetPassword(Long userId);
}
