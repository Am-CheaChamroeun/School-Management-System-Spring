package school_management_system.com.school_management_system.user;

import school_management_system.com.school_management_system.common.validation.FitsPasswordHash;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ChangePasswordRequest(
        @NotBlank String currentPassword,
        @NotBlank @Size(min = 8) @FitsPasswordHash String newPassword) {
}
