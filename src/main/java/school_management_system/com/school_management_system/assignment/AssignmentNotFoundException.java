package school_management_system.com.school_management_system.assignment;

import school_management_system.com.school_management_system.common.exception.ResourceNotFoundException;

public class AssignmentNotFoundException extends ResourceNotFoundException {

    public AssignmentNotFoundException(Long id) {
        super("Assignment not found: " + id);
    }
}
