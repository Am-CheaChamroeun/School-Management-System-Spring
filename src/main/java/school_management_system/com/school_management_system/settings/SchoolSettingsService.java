package school_management_system.com.school_management_system.settings;

import org.springframework.security.access.prepost.PreAuthorize;

public interface SchoolSettingsService {

    SchoolSettingsResponse get();

    @PreAuthorize("hasRole('ADMIN')")
    SchoolSettingsResponse update(SchoolSettingsRequest request);
}
