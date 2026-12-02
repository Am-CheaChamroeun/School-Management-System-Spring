package school_management_system.com.school_management_system.grading;

import java.math.BigDecimal;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record GradingScaleRequest(
        @NotBlank(message = "name is required") @Size(max = 100) String name,
        @NotEmpty(message = "bands must not be empty") @Size(max = 20) List<@Valid Band> bands) {

    public record Band(
            @NotBlank(message = "letter is required") @Size(max = 5) String letter,
            @NotNull(message = "minScore is required") @Min(0) @Max(100) Integer minScore,
            @NotNull(message = "gradePoint is required") @DecimalMin("0.00") @DecimalMax("9.99")
            @Digits(integer = 1, fraction = 2) BigDecimal gradePoint) {
    }
}
