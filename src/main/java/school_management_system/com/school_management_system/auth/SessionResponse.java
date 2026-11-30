package school_management_system.com.school_management_system.auth;

import java.time.Instant;

public record SessionResponse(
        String id,
        Instant signedInAt,
        Instant lastRefreshedAt,
        String clientAddress,
        String userAgent,
        boolean current) {
}
