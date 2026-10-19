package school_management_system.com.school_management_system.auth;

import java.util.Optional;

/**
 * Tracks which refresh tokens are currently valid. Backed by Redis: a token
 * is valid exactly as long as its key exists, so expiry is handled by Redis's
 * TTL instead of an "expiresAt"/"revoked" column that has to be checked by hand.
 */
public interface RefreshTokenStore {

    void store(String tokenHash, Long userId, long ttlMs);

    Optional<Long> findUserId(String tokenHash);

    void revoke(String tokenHash);
}

