package school_management_system.com.school_management_system.notification;

import java.time.LocalDateTime;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import school_management_system.com.school_management_system.common.response.PageResponse;
import school_management_system.com.school_management_system.common.security.CurrentUserProvider;

@Service
public class NotificationServiceImpl implements NotificationService {

    private final InAppNotificationRepository notificationRepository;
    private final CurrentUserProvider currentUserProvider;

    public NotificationServiceImpl(
            InAppNotificationRepository notificationRepository,
            CurrentUserProvider currentUserProvider) {
        this.notificationRepository = notificationRepository;
        this.currentUserProvider = currentUserProvider;
    }

    @Override
    public void notify(Long recipientId, NotificationType type, String message) {
        InAppNotification notification = new InAppNotification();
        notification.setRecipientId(recipientId);
        notification.setType(type);
        notification.setMessage(message);
        notification.setRead(false);
        notification.setCreatedAt(LocalDateTime.now());
        notificationRepository.save(notification);
    }

    @Override
    public PageResponse<NotificationResponse> getMyNotifications(int page, int size) {
        Long recipientId = currentUserProvider.getPrincipal().getId();
        Page<InAppNotification> notificationPage = notificationRepository.findByRecipientIdOrderByCreatedAtDesc(
                recipientId, PageRequest.of(page - 1, size));
        return PageResponse.from(notificationPage.map(this::toResponse));
    }

    @Override
    public NotificationResponse markAsRead(Long id) {
        InAppNotification notification = notificationRepository.findById(id)
                .orElseThrow(() -> new NotificationNotFoundException(id));

        if (!notification.getRecipientId().equals(currentUserProvider.getPrincipal().getId())) {
            throw new AccessDeniedException("You can only mark your own notifications as read");
        }

        notification.setRead(true);
        InAppNotification saved = notificationRepository.save(notification);
        return toResponse(saved);
    }

    //   ========================= Private Helper Methods ========================

    private NotificationResponse toResponse(InAppNotification notification) {
        NotificationResponse response = new NotificationResponse();
        response.setId(notification.getId());
        response.setType(notification.getType());
        response.setMessage(notification.getMessage());
        response.setRead(notification.isRead());
        response.setCreatedAt(notification.getCreatedAt());
        return response;
    }
}
