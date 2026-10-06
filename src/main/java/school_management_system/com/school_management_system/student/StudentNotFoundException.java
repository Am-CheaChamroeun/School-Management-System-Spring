package school_management_system.com.school_management_system.student;

import school_management_system.com.school_management_system.common.exception.ResourceNotFoundException;

public class StudentNotFoundException extends ResourceNotFoundException {

    public StudentNotFoundException(Long id) {
        super("Student not found: " + id);
    }
}
