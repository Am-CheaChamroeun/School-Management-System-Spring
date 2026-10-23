package school_management_system.com.school_management_system.feestructure;

import school_management_system.com.school_management_system.common.exception.ResourceNotFoundException;

public class FeeStructureNotFoundException extends ResourceNotFoundException {

    public FeeStructureNotFoundException(Long id) {
        super("Fee structure not found: " + id);
    }
}
