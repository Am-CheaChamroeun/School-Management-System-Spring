package school_management_system.com.school_management_system.invoice;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import lombok.Data;

@Data
public class PaymentResponse {
    private Long id;
    private Long invoiceId;
    private String receiptNumber;
    private PaymentKind kind;
    private BigDecimal amount;
    private LocalDate paidDate;
    private PaymentMethod method;
    private String reference;
    private Long reversedPaymentId;
    private String reason;
    private Long recordedBy;
    private LocalDateTime createdAt;
    private BigDecimal invoiceBalance;
    private InvoiceStatus currentInvoiceStatus;
}
