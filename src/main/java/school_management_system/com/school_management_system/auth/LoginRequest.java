package school_management_system.com.school_management_system.auth;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record LoginRequest(
        @Schema(example = "admin@demo.invalid") @NotBlank @Email String email,
        @Schema(example = "your-password") @NotBlank String password) {
}
