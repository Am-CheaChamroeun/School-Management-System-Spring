package school_management_system.com.school_management_system.auth;

import org.springframework.stereotype.Component;

import school_management_system.com.school_management_system.user.User;

/** Switches a person's sign-in off and on. Switching off ends every session. */
@Component
public class AccountAccess {

    private final RefreshTokenStore refreshTokenStore;

    public AccountAccess(RefreshTokenStore refreshTokenStore) {
        this.refreshTokenStore = refreshTokenStore;
    }

    /** Safe to call for a person without an account. */
    public void disable(User user) {
        if (user == null) {
            return;
        }
        user.setEnabled(false);
        user.invalidateTokens();
        refreshTokenStore.revokeAll(user.getId());
    }

    public void enable(User user) {
        if (user != null && user.getSuspendedAt() == null) {
            user.setEnabled(true);
        }
    }
}
