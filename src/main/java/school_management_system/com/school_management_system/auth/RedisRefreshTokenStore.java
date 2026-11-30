package school_management_system.com.school_management_system.auth;

import java.time.Duration;
import java.util.Optional;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

@Component
public class RedisRefreshTokenStore implements RefreshTokenStore {

    private static final String KEY_PREFIX = "refresh_token:";

    private final StringRedisTemplate redisTemplate;

    public RedisRefreshTokenStore(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    @Override
    public void store(String tokenHash, Long userId, long ttlMs) {
        redisTemplate.opsForValue().set(key(tokenHash), userId.toString(), Duration.ofMillis(ttlMs));
    }

    @Override
    public Optional<Long> findUserId(String tokenHash) {
        return Optional.ofNullable(redisTemplate.opsForValue().get(key(tokenHash))).map(Long::valueOf);
    }

    @Override
    public void revoke(String tokenHash) {
        redisTemplate.delete(key(tokenHash));
    }

    private String key(String tokenHash) {
        return KEY_PREFIX + tokenHash;
    }
}
