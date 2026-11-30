package school_management_system.com.school_management_system.classroom;

import school_management_system.com.school_management_system.common.exception.ResourceNotFoundException;

public class ClassRoomNotFoundException extends ResourceNotFoundException {

    public ClassRoomNotFoundException(Long id) {
        super("ClassRoom not found: " + id);
    }
}
