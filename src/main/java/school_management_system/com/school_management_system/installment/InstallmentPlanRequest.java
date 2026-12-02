package school_management_system.com.school_management_system.installment;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record InstallmentPlanRequest(
        @NotNull(message = "installments are required")
        @Size(min = 2, max = 24, message = "a plan has between 2 and 24 installments")
        List<@Valid @NotNull Part> installments) {

    public record Part(
            @NotNull(message = "dueDate is required") LocalDate dueDate,
            @NotNull(message = "amount is required")
            @DecimalMin(value = "0.01", message = "amount must be greater than 0")
            @Digits(integer = 8, fraction = 2, message = "amount must have at most 8 digits and 2 decimal places")
            BigDecimal amount) {
    }
}
