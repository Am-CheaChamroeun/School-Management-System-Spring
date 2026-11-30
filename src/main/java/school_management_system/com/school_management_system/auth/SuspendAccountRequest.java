package school_management_system.com.school_management_system.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SuspendAccountRequest(
        @NotBlank(message = "reason is required") @Size(max = 500) String reason) {
}
