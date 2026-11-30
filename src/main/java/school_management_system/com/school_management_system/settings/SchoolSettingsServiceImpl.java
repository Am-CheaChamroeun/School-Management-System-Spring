package school_management_system.com.school_management_system.settings;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SchoolSettingsServiceImpl implements SchoolSettingsService {

    private final SchoolProfile profile;
    private final SchoolSettingsRepository repository;

    public SchoolSettingsServiceImpl(SchoolProfile profile, SchoolSettingsRepository repository) {
        this.profile = profile;
        this.repository = repository;
    }

    @Override
    @Transactional(readOnly = true)
    public SchoolSettingsResponse get() {
        return SchoolSettingsResponse.from(profile.current());
    }

    @Override
    @Transactional
    public SchoolSettingsResponse update(SchoolSettingsRequest request) {
        SchoolSettings settings = profile.current();
        settings.setSchoolName(request.schoolName().trim());
        settings.setAddress(request.address());
        settings.setPhoneNumber(request.phoneNumber());
        settings.setEmail(request.email());
        settings.setCurrency(request.currency());
        settings.setDocumentFooter(request.documentFooter());
        return SchoolSettingsResponse.from(repository.save(settings));
    }
}
