package school_management_system.com.school_management_system.invoice;

import java.util.List;

public interface PaymentService {

    PaymentResponse recordPayment(Long invoiceId, PaymentRequest request);

    List<PaymentResponse> getPaymentsForInvoice(Long invoiceId);
}
