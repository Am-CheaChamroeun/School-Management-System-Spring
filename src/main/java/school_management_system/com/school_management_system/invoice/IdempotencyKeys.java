package school_management_system.com.school_management_system.invoice;

import school_management_system.com.school_management_system.common.exception.ApiException;

/** The key may arrive in the Idempotency-Key header or in the body. */
final class IdempotencyKeys {

    private IdempotencyKeys() {
    }

    static String resolve(String header, String body) {
        String fromHeader = normalise(header);
        String fromBody = normalise(body);
        if (fromHeader != null && fromBody != null && !fromHeader.equals(fromBody)) {
            throw ApiException.badRequest("Idempotency-Key header and idempotencyKey field do not match");
        }
        String key = fromHeader != null ? fromHeader : fromBody;
        if (key != null && key.length() > 100) {
            throw ApiException.badRequest("Idempotency key must be at most 100 characters");
        }
        return key;
    }

    static String normalise(String key) {
        return key == null || key.isBlank() ? null : key.trim();
    }

    static ApiException reused() {
        return ApiException.conflict("This idempotency key was already used for a different request");
    }
}
