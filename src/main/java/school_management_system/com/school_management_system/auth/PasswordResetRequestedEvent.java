package school_management_system.com.school_management_system.auth;

/** An administrator reset an account's password; the link goes out after the change is saved. */
public record PasswordResetRequestedEvent(Long userId) {
}
