package school_management_system.com.school_management_system.teacher;

import school_management_system.com.school_management_system.common.exception.ResourceNotFoundException;

public class TeacherNotFoundException extends ResourceNotFoundException {

    public TeacherNotFoundException(Long id) {
        super("Teacher not found: " + id);
    }
}
