package school_management_system.com.school_management_system.finance;

import java.time.LocalDate;

import org.springframework.security.access.prepost.PreAuthorize;

public interface StatementService {

    @PreAuthorize("hasAnyRole('ADMIN', 'STUDENT', 'PARENT')")
    PaymentReceipt getReceipt(Long invoiceId, Long paymentId);

    @PreAuthorize("hasAnyRole('ADMIN', 'STUDENT', 'PARENT')")
    byte[] getReceiptPdf(Long invoiceId, Long paymentId);

    @PreAuthorize("hasAnyRole('ADMIN', 'STUDENT', 'PARENT')")
    Statement getStatement(Long studentId, LocalDate from, LocalDate to);

    @PreAuthorize("hasAnyRole('ADMIN', 'STUDENT', 'PARENT')")
    byte[] getStatementPdf(Long studentId, LocalDate from, LocalDate to);
}
