package school_management_system.com.school_management_system.term;

import school_management_system.com.school_management_system.common.exception.ResourceNotFoundException;

public class TermNotFoundException extends ResourceNotFoundException {

    public TermNotFoundException(Long id) {
        super("Term not found: " + id);
    }
}
