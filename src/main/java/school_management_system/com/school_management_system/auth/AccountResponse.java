package school_management_system.com.school_management_system.auth;

import java.time.LocalDateTime;

import school_management_system.com.school_management_system.user.Role;
import school_management_system.com.school_management_system.user.User;

public record AccountResponse(
        Long id,
        String email,
        Role role,
        boolean enabled,
        LocalDateTime createdAt,
        LocalDateTime suspendedAt,
        String suspensionReason) {

    static AccountResponse from(User user) {
        return new AccountResponse(user.getId(), user.getEmail(), user.getRole(), user.isEnabled(),
                user.getCreatedAt(), user.getSuspendedAt(), user.getSuspensionReason());
    }
}
