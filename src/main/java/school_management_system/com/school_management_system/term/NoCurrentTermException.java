package school_management_system.com.school_management_system.term;

import school_management_system.com.school_management_system.common.exception.ResourceNotFoundException;

public class NoCurrentTermException extends ResourceNotFoundException {

    public NoCurrentTermException() {
        super("No term is currently active");
    }
}
