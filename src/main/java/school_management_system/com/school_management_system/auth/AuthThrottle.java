package school_management_system.com.school_management_system.auth;

import java.time.Duration;
import java.util.List;
import java.util.Locale;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

import school_management_system.com.school_management_system.common.exception.TooManyRequestsException;

/**
 * Slows down password guessing and reset-email flooding with counters in Redis.
 * An attempt is counted before it runs, so parallel guesses cannot slip past;
 * a successful sign-in gives its count back.
 */
@Component
@EnableConfigurationProperties(AuthRateLimitProperties.class)
public class AuthThrottle {

    // Increment and set the expiry in one step. Returns {count, milliseconds left}.
    @SuppressWarnings("rawtypes")
    private static final DefaultRedisScript<List> HIT = new DefaultRedisScript<>("""
            local count = redis.call('INCR', KEYS[1])
            if count == 1 then redis.call('PEXPIRE', KEYS[1], ARGV[1]) end
            return {count, redis.call('PTTL', KEYS[1])}
            """, List.class);

    private final StringRedisTemplate redisTemplate;
    private final AuthRateLimitProperties limits;

    public AuthThrottle(StringRedisTemplate redisTemplate, AuthRateLimitProperties limits) {
        this.redisTemplate = redisTemplate;
        this.limits = limits;
    }

    public void beforeLogin(String email, String address) {
        hit(loginAccountKey(email, address), limits.loginPerAccount(), limits.loginWindow());
        hit(loginAddressKey(address), limits.loginPerAddress(), limits.loginWindow());
    }

    public void loginSucceeded(String email, String address) {
        if (!limits.enabled()) {
            return;
        }
        redisTemplate.delete(loginAccountKey(email, address));
        redisTemplate.opsForValue().decrement(loginAddressKey(address));
    }

    public void beforeForgotPassword(String email, String address) {
        hit("rate:forgot:address:" + address, limits.forgotPerAddress(), limits.passwordWindow());
        hit("rate:forgot:account:" + hash(email), limits.forgotPerAccount(), limits.passwordWindow());
    }

    public void beforeResetPassword(String address) {
        hit("rate:reset:address:" + address, limits.resetPerAddress(), limits.passwordWindow());
    }

    private void hit(String key, int limit, Duration window) {
        if (!limits.enabled()) {
            return;
        }
        List<?> result = redisTemplate.execute(HIT, List.of(key), String.valueOf(window.toMillis()));
        long count = ((Number) result.get(0)).longValue();
        if (count > limit) {
            long millisLeft = ((Number) result.get(1)).longValue();
            throw new TooManyRequestsException(Math.max(1, (millisLeft + 999) / 1000));
        }
    }

    private String loginAccountKey(String email, String address) {
        return "rate:login:account:" + hash(email) + ":" + address;
    }

    private String loginAddressKey(String address) {
        return "rate:login:address:" + address;
    }

    // Email addresses are personal data, so keys hold only their hash.
    private String hash(String email) {
        return RefreshTokenHasher.hash(email.trim().toLowerCase(Locale.ROOT));
    }
}
