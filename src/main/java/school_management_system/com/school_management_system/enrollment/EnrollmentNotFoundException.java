package school_management_system.com.school_management_system.enrollment;

import school_management_system.com.school_management_system.common.exception.ResourceNotFoundException;

public class EnrollmentNotFoundException extends ResourceNotFoundException {

    public EnrollmentNotFoundException(Long id) {
        super("Enrollment not found: " + id);
    }
}
