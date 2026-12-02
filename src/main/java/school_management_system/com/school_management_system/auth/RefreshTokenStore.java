package school_management_system.com.school_management_system.auth;

import java.util.Optional;
import java.util.Set;

public interface RefreshTokenStore {

    void store(String tokenHash, Long userId, long ttlMs);

    Optional<Long> findUserId(String tokenHash);

    /**
     * Reads and deletes in one atomic step, so a token can be used only once
     * even when several requests present it at the same moment.
     */
    Optional<Long> consume(String tokenHash);

    void revoke(String tokenHash);

    /** The hashes of every refresh token this user can still use. */
    Set<String> findTokenHashes(Long userId);

    void revokeAll(Long userId);
}
