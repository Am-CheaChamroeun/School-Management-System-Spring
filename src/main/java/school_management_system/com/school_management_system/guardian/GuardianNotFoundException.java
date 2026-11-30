package school_management_system.com.school_management_system.guardian;

import school_management_system.com.school_management_system.common.exception.ResourceNotFoundException;

public class GuardianNotFoundException extends ResourceNotFoundException {

    public GuardianNotFoundException(Long id) {
        super("Guardian not found: " + id);
    }
}
