package school_management_system.com.school_management_system.notification;

import school_management_system.com.school_management_system.common.exception.ResourceNotFoundException;

public class NotificationNotFoundException extends ResourceNotFoundException {

    public NotificationNotFoundException(Long id) {
        super("Notification not found: " + id);
    }
}
