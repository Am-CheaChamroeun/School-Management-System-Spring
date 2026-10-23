package school_management_system.com.school_management_system.leave;

import school_management_system.com.school_management_system.common.exception.ResourceNotFoundException;

public class LeaveRequestNotFoundException extends ResourceNotFoundException {

    public LeaveRequestNotFoundException(Long id) {
        super("Leave request not found: " + id);
    }
}
