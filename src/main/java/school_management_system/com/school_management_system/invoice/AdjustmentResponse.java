package school_management_system.com.school_management_system.invoice;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import lombok.Data;

@Data
public class AdjustmentResponse {
    private Long id;
    private Long invoiceId;
    private AdjustmentType type;
    private BigDecimal amount;
    private String reason;
    private Long createdBy;
    private LocalDateTime createdAt;
    private BigDecimal invoiceBalance;
    private InvoiceStatus currentInvoiceStatus;

    public static AdjustmentResponse from(InvoiceAdjustment adjustment, Invoice invoice) {
        AdjustmentResponse response = new AdjustmentResponse();
        response.setId(adjustment.getId());
        response.setInvoiceId(invoice.getId());
        response.setType(adjustment.getType());
        response.setAmount(adjustment.getAmount());
        response.setReason(adjustment.getReason());
        response.setCreatedBy(adjustment.getCreatedBy());
        response.setCreatedAt(adjustment.getCreatedAt());
        response.setInvoiceBalance(invoice.balance());
        response.setCurrentInvoiceStatus(invoice.getStatus());
        return response;
    }
}
