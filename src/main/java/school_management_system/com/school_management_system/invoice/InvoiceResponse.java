package school_management_system.com.school_management_system.invoice;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import school_management_system.com.school_management_system.enrollment.StudentSummary;
import school_management_system.com.school_management_system.student.Student;
import lombok.Data;

@Data
public class InvoiceResponse {
    private Long id;
    private StudentSummary student;
    private Long feeStructureId;
    private String description;
    private BigDecimal amount;
    private BigDecimal adjustmentAmount;
    private BigDecimal paidAmount;
    private BigDecimal balance;
    private LocalDate dueDate;
    private InvoiceStatus status;
    private LocalDateTime cancelledAt;
    private String cancellationReason;

    public static InvoiceResponse from(Invoice invoice) {
        InvoiceResponse response = new InvoiceResponse();
        response.setId(invoice.getId());

        Student student = invoice.getStudent();
        response.setStudent(new StudentSummary(student.getId(), student.getFirstName(), student.getLastName()));

        if (invoice.getFeeStructure() != null) {
            response.setFeeStructureId(invoice.getFeeStructure().getId());
        }

        response.setDescription(invoice.getDescription());
        response.setAmount(invoice.getAmount());
        response.setAdjustmentAmount(invoice.getAdjustmentAmount());
        response.setPaidAmount(invoice.getPaidAmount());
        response.setBalance(invoice.balance());
        response.setDueDate(invoice.getDueDate());
        response.setStatus(invoice.getStatus());
        response.setCancelledAt(invoice.getCancelledAt());
        response.setCancellationReason(invoice.getCancellationReason());
        return response;
    }
}
