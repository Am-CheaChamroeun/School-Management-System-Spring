package school_management_system.com.school_management_system.invoice;

import java.math.BigDecimal;
import java.time.LocalDate;

import lombok.Data;
import school_management_system.com.school_management_system.enrollment.StudentSummary;

@Data
public class InvoiceResponse {
    private Long id;
    private StudentSummary student;
    private Long feeStructureId;
    private String description;
    private BigDecimal amount;
    private LocalDate dueDate;
    private InvoiceStatus status;
}
