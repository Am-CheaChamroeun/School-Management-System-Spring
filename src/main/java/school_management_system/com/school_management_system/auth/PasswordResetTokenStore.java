package school_management_system.com.school_management_system.auth;

import java.util.Optional;

/**
 * Tracks outstanding password-reset tokens. Backed by Redis so expiry (and
 * "redeem it once") are handled by deleting the key, the same approach
 * RefreshTokenStore uses for refresh tokens.
 */
public interface PasswordResetTokenStore {

    void store(String tokenHash, Long userId, long ttlMs);

    Optional<Long> findUserId(String tokenHash);

    void invalidate(String tokenHash);
}
