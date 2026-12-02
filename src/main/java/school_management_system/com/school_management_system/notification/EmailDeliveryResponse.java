package school_management_system.com.school_management_system.notification;

import java.time.LocalDateTime;

/** The text of a message is never returned: it may hold personal details. */
public record EmailDeliveryResponse(
        Long id, String recipient, String subject, OutboxStatus status, int attempts,
        LocalDateTime createdAt, LocalDateTime nextAttemptAt, LocalDateTime sentAt, String lastError) {

    static EmailDeliveryResponse from(OutboxEmail email) {
        return new EmailDeliveryResponse(email.getId(), email.getRecipient(), email.getSubject(),
                email.getStatus(), email.getAttempts(), email.getCreatedAt(), email.getNextAttemptAt(),
                email.getSentAt(), email.getLastError());
    }
}
