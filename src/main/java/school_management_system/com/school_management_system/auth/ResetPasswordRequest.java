package school_management_system.com.school_management_system.auth;

import school_management_system.com.school_management_system.common.validation.FitsPasswordHash;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ResetPasswordRequest(
        @NotBlank String token,
        @NotBlank @Size(min = 8) @FitsPasswordHash String newPassword) {
}
