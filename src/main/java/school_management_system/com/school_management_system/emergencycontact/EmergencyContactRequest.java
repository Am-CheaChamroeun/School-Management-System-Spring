package school_management_system.com.school_management_system.emergencycontact;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record EmergencyContactRequest(
        @NotBlank(message = "name is required") @Size(max = 150) String name,
        @NotBlank(message = "relationship is required") @Size(max = 50) String relationship,
        @NotBlank(message = "phoneNumber is required") @Size(max = 30) String phoneNumber,
        @Size(max = 30) String alternatePhoneNumber,
        @Min(value = 1, message = "priority starts at 1") Integer priority,
        @Size(max = 500) String notes) {
}
