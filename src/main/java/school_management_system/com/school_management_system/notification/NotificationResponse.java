package school_management_system.com.school_management_system.notification;

import java.time.LocalDateTime;

import lombok.Data;

@Data
public class NotificationResponse {
    private Long id;
    private NotificationType type;
    private String message;
    private boolean read;
    private LocalDateTime createdAt;
}
