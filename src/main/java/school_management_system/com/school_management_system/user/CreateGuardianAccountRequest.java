package school_management_system.com.school_management_system.user;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateGuardianAccountRequest(
        @NotNull Long guardianId,
        @NotBlank @Size(min = 8) String password) {
}
