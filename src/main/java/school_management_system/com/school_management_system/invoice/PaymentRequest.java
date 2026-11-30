package school_management_system.com.school_management_system.invoice;

import java.math.BigDecimal;
import java.time.LocalDate;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class PaymentRequest {

    @NotNull(message = "amount is required")
    @DecimalMin(value = "0.01", message = "amount must be greater than 0")
    @Digits(integer = 8, fraction = 2, message = "amount must have at most 8 digits and 2 decimal places")
    private BigDecimal amount;

    @NotNull(message = "paidDate is required")
    private LocalDate paidDate;

    @NotNull(message = "method is required")
    private PaymentMethod method;

    /** Bank slip or receipt-book number, if there is one. */
    @Size(max = 100, message = "reference must be at most 100 characters")
    private String reference;

    /** Same as the Idempotency-Key header: a retry with the same key is not recorded twice. */
    @Size(max = 100, message = "idempotencyKey must be at most 100 characters")
    private String idempotencyKey;
}
