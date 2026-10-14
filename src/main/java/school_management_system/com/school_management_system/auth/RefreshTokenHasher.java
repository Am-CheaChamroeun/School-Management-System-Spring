package school_management_system.com.school_management_system.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * Refresh tokens are looked up by exact match (findByTokenHash), which needs
 * a deterministic hash - unlike passwords, which use salted BCrypt and are
 * only ever checked one candidate at a time via matches().
 */
final class RefreshTokenHasher {

    private RefreshTokenHasher() {
    }

    static String hash(String rawToken) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hashBytes = digest.digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hashBytes);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }
}
