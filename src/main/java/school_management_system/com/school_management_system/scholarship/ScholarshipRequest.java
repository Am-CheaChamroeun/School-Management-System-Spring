package school_management_system.com.school_management_system.scholarship;

import java.math.BigDecimal;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ScholarshipRequest(
        @NotBlank(message = "name is required") @Size(max = 100) String name,
        @NotNull(message = "type is required") ScholarshipType type,
        @NotNull(message = "mode is required") AwardMode mode,
        @Schema(description = "A percentage of the invoice amount, or a fixed amount")
        @NotNull(message = "value is required")
        @DecimalMin(value = "0.01", message = "value must be greater than 0")
        @Digits(integer = 8, fraction = 2, message = "value must have at most 8 digits and 2 decimal places")
        BigDecimal value,
        Boolean active) {
}
