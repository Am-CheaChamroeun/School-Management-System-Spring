package school_management_system.com.school_management_system.rollover;

import org.springframework.security.access.prepost.PreAuthorize;

public interface RolloverService {

    @PreAuthorize("hasRole('ADMIN')")
    RolloverResponse preview(RolloverRequest request);

    @PreAuthorize("hasRole('ADMIN')")
    RolloverResponse execute(RolloverRequest request);
}
