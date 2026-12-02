package school_management_system.com.school_management_system.settings;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record SchoolSettingsRequest(
        @NotBlank(message = "schoolName is required") @Size(max = 150) String schoolName,
        @Size(max = 300) String address,
        @Size(max = 30) String phoneNumber,
        @Email @Size(max = 150) String email,
        @NotBlank(message = "currency is required")
        @Pattern(regexp = "[A-Z]{3}", message = "currency must be a three letter code such as USD")
        String currency,
        @Size(max = 300) String documentFooter) {
}
