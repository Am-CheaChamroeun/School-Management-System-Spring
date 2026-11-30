package school_management_system.com.school_management_system.notification;

import school_management_system.com.school_management_system.common.response.PageResponse;

public interface NotificationService {

    void notify(Long recipientId, NotificationType type, String message);

    PageResponse<NotificationResponse> getMyNotifications(int page, int size);

    NotificationResponse markAsRead(Long id);

    PageResponse<NotificationResponse> getMyUnread(int page, int size);

    UnreadCountResponse countMyUnread();

    MarkedReadResponse markAllAsRead();
}
