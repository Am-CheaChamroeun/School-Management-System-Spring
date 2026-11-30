package school_management_system.com.school_management_system.invoice;

import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;

public interface PaymentService {

    @PreAuthorize("hasRole('ADMIN')")
    PaymentResponse recordPayment(Long invoiceId, PaymentRequest request);

    List<PaymentResponse> getPaymentsForInvoice(Long invoiceId);
}
