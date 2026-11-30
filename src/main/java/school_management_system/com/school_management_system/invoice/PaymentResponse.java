package school_management_system.com.school_management_system.invoice;

import java.math.BigDecimal;
import java.time.LocalDate;

import lombok.Data;

@Data
public class PaymentResponse {
    private Long id;
    private Long invoiceId;
    private BigDecimal amount;
    private LocalDate paidDate;
    private PaymentMethod method;
    private InvoiceStatus currentInvoiceStatus;
}
