package school_management_system.com.school_management_system.notification;

import org.springframework.security.access.prepost.PreAuthorize;

import school_management_system.com.school_management_system.common.response.PageResponse;

public interface EmailDeliveryService {

    @PreAuthorize("hasRole('ADMIN')")
    PageResponse<EmailDeliveryResponse> search(OutboxStatus status, int page, int size);

    /** Queues a message that was given up on once more. */
    @PreAuthorize("hasRole('ADMIN')")
    EmailDeliveryResponse retry(Long id);
}
