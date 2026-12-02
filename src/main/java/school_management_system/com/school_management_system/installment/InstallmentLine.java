package school_management_system.com.school_management_system.installment;

import java.math.BigDecimal;
import java.time.LocalDate;

public record InstallmentLine(
        int sequence, LocalDate dueDate, BigDecimal amount, BigDecimal paid, BigDecimal remaining,
        InstallmentStatus status) {
}
