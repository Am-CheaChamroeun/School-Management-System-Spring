package school_management_system.com.school_management_system.auth;

import io.jsonwebtoken.JwtBuilder;
import java.util.Date;
import java.util.UUID;

import javax.crypto.SecretKey;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import school_management_system.com.school_management_system.user.UserPrincipal;

/**
 * Issues and verifies the two kinds of JWT this app uses: a short-lived
 * "access" token (sent on every request) and a longer-lived "refresh" token
 * (only sent to /api/auth/refresh). Both are signed with the same secret but
 * carry a "type" claim so one can never be used in place of the other.
 */
@Service
public class JwtService {

    private static final String TYPE_CLAIM = "type";
    private static final String ACCESS_TYPE = "access";
    private static final String REFRESH_TYPE = "refresh";
    private static final String VERSION_CLAIM = "ver";
    private static final String SESSION_CLAIM = "sid";

    private final SecretKey signingKey;
    private final long accessTokenExpirationMs;
    private final long refreshTokenExpirationMs;

    public JwtService(
            @Value("${jwt.secret}") String secret,
            @Value("${jwt.access-token-expiration-ms}") long accessTokenExpirationMs,
            @Value("${jwt.refresh-token-expiration-ms}") long refreshTokenExpirationMs) {
        this.signingKey = Keys.hmacShaKeyFor(secret.getBytes());
        this.accessTokenExpirationMs = accessTokenExpirationMs;
        this.refreshTokenExpirationMs = refreshTokenExpirationMs;
    }

    public long getAccessTokenExpirationMs() {
        return accessTokenExpirationMs;
    }

    public long getRefreshTokenExpirationMs() {
        return refreshTokenExpirationMs;
    }

    public String generateAccessToken(UserPrincipal principal) {
        return buildToken(principal, ACCESS_TYPE, accessTokenExpirationMs);
    }

    public String generateRefreshToken(UserPrincipal principal) {
        return buildToken(principal, REFRESH_TYPE, refreshTokenExpirationMs);
    }

    private String buildToken(UserPrincipal principal, String type, long expirationMs) {
        Date now = new Date();
        JwtBuilder builder = Jwts.builder()
                // Unique per token: two issued in the same second are never identical.
                .id(UUID.randomUUID().toString())
                .claim(VERSION_CLAIM, principal.getTokenVersion())
                .subject(principal.getUsername())
                .claim("userId", principal.getId())
                .claim(TYPE_CLAIM, type)
                .issuedAt(now)
                .expiration(new Date(now.getTime() + expirationMs))
                .signWith(signingKey);
        if (principal.getSessionId() != null) {
            builder.claim(SESSION_CLAIM, principal.getSessionId());
        }
        return builder.compact();
    }

    /** Null for tokens issued before sessions existed. */
    public String extractSessionId(String token) {
        return parseClaims(token).get(SESSION_CLAIM, String.class);
    }

    public String extractEmail(String token) {
        return parseClaims(token).getSubject();
    }

    /** Tokens issued before versions existed count as version 0. */
    public int extractTokenVersion(String token) {
        Integer version = parseClaims(token).get(VERSION_CLAIM, Integer.class);
        return version == null ? 0 : version;
    }

    public boolean isAccessToken(String token) {
        return isValid(token, ACCESS_TYPE);
    }

    public boolean isRefreshToken(String token) {
        return isValid(token, REFRESH_TYPE);
    }

    private boolean isValid(String token, String expectedType) {
        try {
            Claims claims = parseClaims(token);
            return expectedType.equals(claims.get(TYPE_CLAIM, String.class));
        } catch (JwtException | IllegalArgumentException e) {
            return false;
        }
    }

    private Claims parseClaims(String token) {
        return Jwts.parser()
                .verifyWith(signingKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }
}
