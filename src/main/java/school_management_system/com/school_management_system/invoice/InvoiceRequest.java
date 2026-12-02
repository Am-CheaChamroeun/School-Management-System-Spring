package school_management_system.com.school_management_system.invoice;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.LocalDate;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class InvoiceRequest {

    @NotNull(message = "studentId is required")
    @Schema(example = "1")
    private Long studentId;

    @NotBlank(message = "description is required")
    @Size(max = 255, message = "description must be at most 255 characters")
    @Schema(example = "Term 1 tuition")
    private String description;

    @NotNull(message = "amount is required")
    @DecimalMin(value = "0.01", message = "amount must be greater than 0")
    @Digits(integer = 8, fraction = 2, message = "amount must have at most 8 digits and 2 decimal places")
    @Schema(example = "250.00")
    private BigDecimal amount;

    @NotNull(message = "dueDate is required")
    @Schema(example = "2026-02-01")
    private LocalDate dueDate;
}
