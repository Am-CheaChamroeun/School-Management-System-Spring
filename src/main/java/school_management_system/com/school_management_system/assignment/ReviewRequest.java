package school_management_system.com.school_management_system.assignment;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Size;

public record ReviewRequest(
        @DecimalMin(value = "0", message = "score cannot be negative")
        @Digits(integer = 4, fraction = 2) BigDecimal score,
        @Size(max = 2000) String feedback) {
}
