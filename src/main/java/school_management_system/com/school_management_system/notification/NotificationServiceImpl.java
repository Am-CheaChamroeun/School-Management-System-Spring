package school_management_system.com.school_management_system.notification;

import java.time.LocalDateTime;

import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.Sort;
import org.springframework.data.domain.Page;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import school_management_system.com.school_management_system.common.response.PageResponse;
import school_management_system.com.school_management_system.common.response.Paging;
import school_management_system.com.school_management_system.common.security.CurrentUserProvider;

@Service
public class NotificationServiceImpl implements NotificationService {

    private final InAppNotificationRepository notificationRepository;
    private final CurrentUserProvider currentUserProvider;
    private final NotificationMutes mutes;

    public NotificationServiceImpl(
            InAppNotificationRepository notificationRepository,
            CurrentUserProvider currentUserProvider,
            NotificationMutes mutes) {
        this.notificationRepository = notificationRepository;
        this.currentUserProvider = currentUserProvider;
        this.mutes = mutes;
    }

    @Override
    @Transactional
    public void notify(Long recipientId, NotificationType type, String message) {
        if (mutes.isInAppMuted(recipientId, NotificationCategory.of(type))) {
            return;
        }
        InAppNotification notification = new InAppNotification();
        notification.setRecipientId(recipientId);
        notification.setType(type);
        notification.setMessage(message);
        notification.setRead(false);
        notification.setCreatedAt(LocalDateTime.now());
        notificationRepository.save(notification);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<NotificationResponse> getMyNotifications(int page, int size) {
        Long recipientId = currentUserProvider.getPrincipal().getId();
        Page<InAppNotification> notificationPage = notificationRepository.findByRecipientIdOrderByCreatedAtDesc(
                recipientId, Paging.of(page, size, Sort.by(Sort.Direction.DESC, "id")));
        return PageResponse.from(notificationPage.map(this::toResponse));
    }

    @Override
    @Transactional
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

    @Override
    @Transactional(readOnly = true)
    public PageResponse<NotificationResponse> getMyUnread(int page, int size) {
        return PageResponse.from(notificationRepository
                .findByRecipientIdAndReadFalse(currentUserProvider.getPrincipal().getId(),
                        Paging.of(page, size, Sort.by(Sort.Direction.DESC, "id")))
                .map(this::toResponse));
    }

    @Override
    @Transactional(readOnly = true)
    public UnreadCountResponse countMyUnread() {
        return new UnreadCountResponse(
                notificationRepository.countByRecipientIdAndReadFalse(currentUserProvider.getPrincipal().getId()));
    }

    @Override
    @Transactional
    public MarkedReadResponse markAllAsRead() {
        return new MarkedReadResponse(
                notificationRepository.markAllRead(currentUserProvider.getPrincipal().getId()));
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
