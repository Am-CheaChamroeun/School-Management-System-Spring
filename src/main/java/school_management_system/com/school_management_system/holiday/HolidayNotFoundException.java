package school_management_system.com.school_management_system.holiday;

import school_management_system.com.school_management_system.common.exception.ResourceNotFoundException;

public class HolidayNotFoundException extends ResourceNotFoundException {

    public HolidayNotFoundException(Long id) {
        super("Holiday not found: " + id);
    }
}
