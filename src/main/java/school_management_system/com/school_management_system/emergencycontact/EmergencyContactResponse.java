package school_management_system.com.school_management_system.emergencycontact;

public record EmergencyContactResponse(
        Long id, String name, String relationship, String phoneNumber, String alternatePhoneNumber, int priority,
        String notes) {
}
