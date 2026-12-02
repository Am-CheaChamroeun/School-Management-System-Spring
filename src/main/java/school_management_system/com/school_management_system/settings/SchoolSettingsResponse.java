package school_management_system.com.school_management_system.settings;

public record SchoolSettingsResponse(
        String schoolName, String address, String phoneNumber, String email, String currency,
        String documentFooter) {

    static SchoolSettingsResponse from(SchoolSettings settings) {
        return new SchoolSettingsResponse(settings.getSchoolName(), settings.getAddress(),
                settings.getPhoneNumber(), settings.getEmail(), settings.getCurrency(),
                settings.getDocumentFooter());
    }
}
