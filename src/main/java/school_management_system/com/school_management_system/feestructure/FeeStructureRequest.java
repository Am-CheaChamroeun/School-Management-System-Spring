package school_management_system.com.school_management_system.feestructure;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class FeeStructureRequest {

    @NotNull(message = "gradeLevel is required")
    private Integer gradeLevel;

    @NotNull(message = "termId is required")
    private Long termId;

    @NotBlank(message = "description is required")
    private String description;

    @NotNull(message = "amount is required")
    @DecimalMin(value = "0.01", message = "amount must be greater than 0")
    private BigDecimal amount;
}
