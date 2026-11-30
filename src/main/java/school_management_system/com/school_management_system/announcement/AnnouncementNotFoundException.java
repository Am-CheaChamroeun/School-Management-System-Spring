package school_management_system.com.school_management_system.announcement;

import school_management_system.com.school_management_system.common.exception.ResourceNotFoundException;

public class AnnouncementNotFoundException extends ResourceNotFoundException {

    public AnnouncementNotFoundException(Long id) {
        super("Announcement not found: " + id);
    }
}
