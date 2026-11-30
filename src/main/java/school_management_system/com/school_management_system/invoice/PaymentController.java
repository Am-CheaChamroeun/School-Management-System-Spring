package school_management_system.com.school_management_system.invoice;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;

@RestController
@RequestMapping("api/invoices/{invoiceId}/payments")
public class PaymentController {

    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @Operation(summary = "Record a payment",
            description = "Send an Idempotency-Key header so that retrying the request cannot record the money twice.")
    @PostMapping
    public PaymentResponse create(
            @PathVariable Long invoiceId,
            @RequestHeader(name = "Idempotency-Key", required = false) String idempotencyKey,
            @Valid @RequestBody PaymentRequest request) {
        request.setIdempotencyKey(IdempotencyKeys.resolve(idempotencyKey, request.getIdempotencyKey()));
        return paymentService.recordPayment(invoiceId, request);
    }

    @Operation(summary = "Reverse a payment recorded by mistake",
            description = "Adds a negative record linked to the original payment. The original is kept.")
    @PostMapping("/{paymentId}/reverse")
    public PaymentResponse reverse(
            @PathVariable Long invoiceId,
            @PathVariable Long paymentId,
            @RequestHeader(name = "Idempotency-Key", required = false) String idempotencyKey,
            @Valid @RequestBody ReversalRequest request) {
        request.setIdempotencyKey(IdempotencyKeys.resolve(idempotencyKey, request.getIdempotencyKey()));
        return paymentService.reversePayment(invoiceId, paymentId, request);
    }

    @Operation(summary = "Payment and reversal history; owner, linked parent or admin")
    @GetMapping
    public List<PaymentResponse> getAll(@PathVariable Long invoiceId) {
        return paymentService.getPaymentsForInvoice(invoiceId);
    }
}
