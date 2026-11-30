package school_management_system.com.school_management_system.scholarship;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RevokeRequest(@NotBlank(message = "reason is required") @Size(max = 500) String reason) {
}
