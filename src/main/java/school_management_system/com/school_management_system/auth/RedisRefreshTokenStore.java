package school_management_system.com.school_management_system.auth;

import java.time.Duration;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

/**
 * "refresh_token:{hash}" holds the owner and expires with the token.
 * "user_sessions:{userId}" lists a user's hashes so they can all be revoked.
 */
@Component
public class RedisRefreshTokenStore implements RefreshTokenStore {

    private static final String KEY_PREFIX = "refresh_token:";
    private static final String USER_PREFIX = "user_sessions:";

    private final StringRedisTemplate redisTemplate;

    public RedisRefreshTokenStore(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    @Override
    public void store(String tokenHash, Long userId, long ttlMs) {
        Duration ttl = Duration.ofMillis(ttlMs);
        redisTemplate.opsForValue().set(key(tokenHash), userId.toString(), ttl);
        redisTemplate.opsForSet().add(userKey(userId), tokenHash);
        // Every new token lives longest, so the index never expires before its entries.
        redisTemplate.expire(userKey(userId), ttl);
    }

    @Override
    public Optional<Long> findUserId(String tokenHash) {
        return Optional.ofNullable(redisTemplate.opsForValue().get(key(tokenHash))).map(Long::valueOf);
    }

    @Override
    public Optional<Long> consume(String tokenHash) {
        Optional<Long> userId = Optional.ofNullable(redisTemplate.opsForValue().getAndDelete(key(tokenHash)))
                .map(Long::valueOf);
        userId.ifPresent(id -> redisTemplate.opsForSet().remove(userKey(id), tokenHash));
        return userId;
    }

    @Override
    public void revoke(String tokenHash) {
        consume(tokenHash);
    }

    @Override
    public Set<String> findTokenHashes(Long userId) {
        Set<String> members = redisTemplate.opsForSet().members(userKey(userId));
        Set<String> active = new HashSet<>();
        if (members != null) {
            for (String tokenHash : members) {
                if (Boolean.TRUE.equals(redisTemplate.hasKey(key(tokenHash)))) {
                    active.add(tokenHash);
                } else {
                    redisTemplate.opsForSet().remove(userKey(userId), tokenHash);
                }
            }
        }
        return active;
    }

    @Override
    public void revokeAll(Long userId) {
        findTokenHashes(userId).forEach(tokenHash -> redisTemplate.delete(key(tokenHash)));
        redisTemplate.delete(userKey(userId));
    }

    private String key(String tokenHash) {
        return KEY_PREFIX + tokenHash;
    }

    private String userKey(Long userId) {
        return USER_PREFIX + userId;
    }
}
