package school_management_system.com.school_management_system.attendance;

import school_management_system.com.school_management_system.common.exception.ResourceNotFoundException;

public class AttendanceNotFoundException extends ResourceNotFoundException {

    public AttendanceNotFoundException(Long id) {
        super("Attendance not found: " + id);
    }
}
