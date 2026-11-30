package school_management_system.com.school_management_system.timetable;

import school_management_system.com.school_management_system.common.exception.ResourceNotFoundException;

public class TimetableNotFoundException extends ResourceNotFoundException {

    public TimetableNotFoundException(Long id) {
        super("Timetable entry not found: " + id);
    }
}
