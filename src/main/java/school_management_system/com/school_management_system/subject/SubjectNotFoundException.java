package school_management_system.com.school_management_system.subject;

import school_management_system.com.school_management_system.common.exception.ResourceNotFoundException;

public class SubjectNotFoundException extends ResourceNotFoundException {

    public SubjectNotFoundException(Long id) {
        super("Subject not found: " + id);
    }
}
