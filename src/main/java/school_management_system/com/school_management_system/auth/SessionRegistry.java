package school_management_system.com.school_management_system.auth;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import school_management_system.com.school_management_system.audit.AuditAttributes;

/**
 * One session per sign-in, kept across token refreshes.
 * "session:{id}" describes it, "user_session_ids:{userId}" lists a user's
 * sessions and "revoked_session:{id}" refuses its tokens after it is ended.
 */
@Component
public class SessionRegistry {

    private static final Logger log = LoggerFactory.getLogger(SessionRegistry.class);
    private static final String SESSION = "session:";
    private static final String USER = "user_session_ids:";
    private static final String REVOKED = "revoked_session:";
    private static final String REFRESH = "refresh_token:";

    private final StringRedisTemplate redis;
    private final RefreshTokenStore refreshTokenStore;
    private final Clock clock;

    public SessionRegistry(StringRedisTemplate redis, RefreshTokenStore refreshTokenStore, Clock clock) {
        this.redis = redis;
        this.refreshTokenStore = refreshTokenStore;
        this.clock = clock;
    }

    /** Records a sign-in, or the new refresh token of an existing session. */
    public void record(Long userId, String sessionId, String tokenHash, long ttlMs) {
        String key = SESSION + sessionId;
        String now = Instant.now(clock).toString();
        Map<String, String> values = new HashMap<>();
        values.put("userId", userId.toString());
        values.put("tokenHash", tokenHash);
        values.put("lastRefreshedAt", now);
        HttpServletRequest request = currentRequest();
        if (request != null) {
            // Lets the audit log name who a sign-in or refresh was for.
            request.setAttribute(AuditAttributes.ACTOR_USER_ID, userId);
            values.put("clientAddress", request.getRemoteAddr());
            String agent = request.getHeader("User-Agent");
            values.put("userAgent", agent == null ? "" : agent.substring(0, Math.min(agent.length(), 200)));
        }
        redis.opsForHash().putAll(key, values);
        redis.opsForHash().putIfAbsent(key, "signedInAt", now);
        Duration ttl = Duration.ofMillis(ttlMs);
        redis.expire(key, ttl);
        redis.opsForSet().add(USER + userId, sessionId);
        redis.expire(USER + userId, ttl);
    }

    /** Sessions that can still be refreshed, newest first; ended ones are cleared away. */
    public List<SessionResponse> list(Long userId, String currentSessionId) {
        Set<String> ids = redis.opsForSet().members(USER + userId);
        List<SessionResponse> sessions = new ArrayList<>();
        if (ids == null) {
            return sessions;
        }
        for (String id : ids) {
            Map<Object, Object> values = redis.opsForHash().entries(SESSION + id);
            Object tokenHash = values.get("tokenHash");
            if (tokenHash == null || !Boolean.TRUE.equals(redis.hasKey(REFRESH + tokenHash))) {
                forget(userId, id);
                continue;
            }
            sessions.add(new SessionResponse(id, instant(values.get("signedInAt")),
                    instant(values.get("lastRefreshedAt")), (String) values.get("clientAddress"),
                    (String) values.get("userAgent"), id.equals(currentSessionId)));
        }
        sessions.sort(Comparator.comparing(SessionResponse::signedInAt).reversed()
                .thenComparing(SessionResponse::id));
        return sessions;
    }

    /** Returns false when the user has no such session. */
    public boolean revoke(Long userId, String sessionId, long refreshLifetimeMs) {
        if (!Boolean.TRUE.equals(redis.opsForSet().isMember(USER + userId, sessionId))) {
            return false;
        }
        // Marked first, so a refresh running at the same moment cannot keep the session alive.
        redis.opsForValue().set(REVOKED + sessionId, "1", Duration.ofMillis(refreshLifetimeMs));
        Object tokenHash = redis.opsForHash().get(SESSION + sessionId, "tokenHash");
        if (tokenHash != null) {
            refreshTokenStore.revoke(tokenHash.toString());
        }
        forget(userId, sessionId);
        return true;
    }

    /**
     * If Redis cannot be reached the answer is "no": requests keep working, and a
     * revoked access token lasts at most until it expires.
     */
    public boolean isRevoked(String sessionId) {
        try {
            return Boolean.TRUE.equals(redis.hasKey(REVOKED + sessionId));
        } catch (DataAccessException e) {
            log.warn("Could not check whether a session was ended: {}", e.getClass().getSimpleName());
            return false;
        }
    }

    private void forget(Long userId, String sessionId) {
        redis.delete(SESSION + sessionId);
        redis.opsForSet().remove(USER + userId, sessionId);
    }

    private static Instant instant(Object value) {
        return value == null ? Instant.EPOCH : Instant.parse(value.toString());
    }

    private static HttpServletRequest currentRequest() {
        return RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes
                ? attributes.getRequest() : null;
    }
}
