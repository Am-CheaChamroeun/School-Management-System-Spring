package school_management_system.com.school_management_system.audit;

import java.time.LocalDateTime;

import school_management_system.com.school_management_system.user.Role;

public record AuditEntryResponse(
        Long id, LocalDateTime occurredAt, Long actorUserId, Role actorRole, String method, String route,
        String pathParameters, int status, String clientAddress, String requestId) {

    static AuditEntryResponse from(AuditEntry entry) {
        return new AuditEntryResponse(entry.getId(), entry.getOccurredAt(), entry.getActorUserId(),
                entry.getActorRole(), entry.getMethod(), entry.getRoute(), entry.getPathParameters(),
                entry.getStatus(), entry.getClientAddress(), entry.getRequestId());
    }
}
