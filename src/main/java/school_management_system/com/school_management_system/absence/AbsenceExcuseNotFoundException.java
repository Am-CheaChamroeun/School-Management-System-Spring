package school_management_system.com.school_management_system.absence;

import school_management_system.com.school_management_system.common.exception.ResourceNotFoundException;

public class AbsenceExcuseNotFoundException extends ResourceNotFoundException {

    public AbsenceExcuseNotFoundException(Long id) {
        super("Absence excuse not found: " + id);
    }
}
