package school_management_system.com.school_management_system.invoice;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class AdjustmentRequest {

    @NotNull(message = "type is required")
    @Schema(example = "DISCOUNT")
    private AdjustmentType type;

    /** Always positive; the type decides whether it adds or subtracts. */
    @NotNull(message = "amount is required")
    @DecimalMin(value = "0.01", message = "amount must be greater than 0")
    @Digits(integer = 8, fraction = 2, message = "amount must have at most 8 digits and 2 decimal places")
    @Schema(example = "25.00")
    private BigDecimal amount;

    @NotBlank(message = "reason is required")
    @Size(max = 500, message = "reason must be at most 500 characters")
    @Schema(example = "Sibling discount")
    private String reason;

    @Size(max = 100, message = "idempotencyKey must be at most 100 characters")
    private String idempotencyKey;
}
