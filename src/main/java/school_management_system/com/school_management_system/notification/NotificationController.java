package school_management_system.com.school_management_system.notification;

import io.swagger.v3.oas.annotations.Operation;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import school_management_system.com.school_management_system.common.response.PageResponse;

@RestController
@RequestMapping("api/notifications")
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @Operation(summary = "Own notifications, newest first")
    @GetMapping
    public PageResponse<NotificationResponse> getMyNotifications(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return notificationService.getMyNotifications(page, size);
    }

    @Operation(summary = "Your unread notifications, newest first")
    @GetMapping("/unread")
    public PageResponse<NotificationResponse> getMyUnread(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return notificationService.getMyUnread(page, size);
    }

    @Operation(summary = "How many notifications you have not read")
    @GetMapping("/unread-count")
    public UnreadCountResponse countMyUnread() {
        return notificationService.countMyUnread();
    }

    @Operation(summary = "Mark all your notifications as read")
    @PatchMapping("/read-all")
    public MarkedReadResponse markAllAsRead() {
        return notificationService.markAllAsRead();
    }

    @Operation(summary = "Mark own notification read")
    @PatchMapping("/{id}/read")
    public NotificationResponse markAsRead(@PathVariable Long id) {
        return notificationService.markAsRead(id);
    }
}
