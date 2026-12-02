package school_management_system.com.school_management_system.installment;

import java.math.BigDecimal;
import java.util.List;

public record InstallmentPlanResponse(
        Long invoiceId, BigDecimal total, BigDecimal paid, List<InstallmentLine> installments) {
}
