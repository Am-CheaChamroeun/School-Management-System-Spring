package school_management_system.com.school_management_system.invoice;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import school_management_system.com.school_management_system.common.security.CurrentUserProvider;

@Service
public class PaymentServiceImpl implements PaymentService {

    private final PaymentRepository paymentRepository;
    private final InvoiceRepository invoiceRepository;
    private final CurrentUserProvider currentUserProvider;

    public PaymentServiceImpl(
            PaymentRepository paymentRepository,
            InvoiceRepository invoiceRepository,
            CurrentUserProvider currentUserProvider) {
        this.paymentRepository = paymentRepository;
        this.invoiceRepository = invoiceRepository;
        this.currentUserProvider = currentUserProvider;
    }

    @Override
    public PaymentResponse recordPayment(Long invoiceId, PaymentRequest request) {
        Invoice invoice = invoiceRepository.findById(invoiceId)
                .orElseThrow(() -> new InvoiceNotFoundException(invoiceId));

        if (invoice.getStatus() == InvoiceStatus.CANCELLED) {
            throw new InvoiceCancelledException(invoiceId);
        }

        BigDecimal totalPaidSoFar = sumPayments(invoiceId);
        BigDecimal totalAfterThisPayment = totalPaidSoFar.add(request.getAmount());

        // compareTo, not equals - BigDecimal.equals() also checks scale, so
        // 500.00 and 500.0 would be "unequal" even though they're the same
        // amount of money.
        if (totalAfterThisPayment.compareTo(invoice.getAmount()) > 0) {
            throw new PaymentExceedsInvoiceAmountException(invoiceId, totalAfterThisPayment, invoice.getAmount());
        }

        Payment payment = new Payment();
        payment.setInvoice(invoice);
        payment.setAmount(request.getAmount());
        payment.setPaidDate(request.getPaidDate());
        payment.setMethod(request.getMethod());
        Payment saved = paymentRepository.save(payment);

        invoice.setStatus(totalAfterThisPayment.compareTo(invoice.getAmount()) == 0
                ? InvoiceStatus.PAID
                : InvoiceStatus.PARTIALLY_PAID);
        invoiceRepository.save(invoice);

        return toResponse(saved);
    }

    @Override
    public List<PaymentResponse> getPaymentsForInvoice(Long invoiceId) {
        Invoice invoice = invoiceRepository.findById(invoiceId)
                .orElseThrow(() -> new InvoiceNotFoundException(invoiceId));

        if (currentUserProvider.isStudent()
                && !invoice.getStudent().getId().equals(currentUserProvider.getOwnStudentId())) {
            throw new AccessDeniedException("Students can only access their own payments");
        }
        if (currentUserProvider.isParent()
                && !currentUserProvider.getOwnStudentIds().contains(invoice.getStudent().getId())) {
            throw new AccessDeniedException("Parents can only access their own children's payments");
        }

        return paymentRepository.findByInvoiceId(invoiceId).stream()
                .map(this::toResponse)
                .toList();
    }

    //   ========================= Private Helper Methods ========================

    private BigDecimal sumPayments(Long invoiceId) {
        return paymentRepository.findByInvoiceId(invoiceId).stream()
                .map(Payment::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private PaymentResponse toResponse(Payment payment) {
        PaymentResponse response = new PaymentResponse();
        response.setId(payment.getId());
        response.setInvoiceId(payment.getInvoice().getId());
        response.setAmount(payment.getAmount());
        response.setPaidDate(payment.getPaidDate());
        response.setMethod(payment.getMethod());
        response.setCurrentInvoiceStatus(payment.getInvoice().getStatus());
        return response;
    }
}
