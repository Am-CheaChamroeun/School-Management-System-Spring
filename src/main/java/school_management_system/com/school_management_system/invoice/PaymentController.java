package school_management_system.com.school_management_system.invoice;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;

@RestController
@RequestMapping("api/invoices/{invoiceId}/payments")
public class PaymentController {

    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @PostMapping
    public PaymentResponse create(@PathVariable Long invoiceId, @Valid @RequestBody PaymentRequest request) {
        return paymentService.recordPayment(invoiceId, request);
    }

    @GetMapping
    public List<PaymentResponse> getAll(@PathVariable Long invoiceId) {
        return paymentService.getPaymentsForInvoice(invoiceId);
    }
}
