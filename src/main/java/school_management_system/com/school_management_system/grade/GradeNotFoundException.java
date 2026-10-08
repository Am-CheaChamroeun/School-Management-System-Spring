package school_management_system.com.school_management_system.grade;

import school_management_system.com.school_management_system.common.exception.ResourceNotFoundException;

public class GradeNotFoundException extends ResourceNotFoundException {

    public GradeNotFoundException(Long id) {
        super("Grade not found: " + id);
    }
}
