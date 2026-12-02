package school_management_system.com.school_management_system.invoice;

import school_management_system.com.school_management_system.installment.InstallmentSchedule;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import school_management_system.com.school_management_system.common.exception.ApiException;
import school_management_system.com.school_management_system.common.security.CurrentUserProvider;

@Service
public class PaymentServiceImpl implements PaymentService {

    private final PaymentRepository paymentRepository;
    private final InvoiceRepository invoiceRepository;
    private final CurrentUserProvider currentUserProvider;
    private final Clock clock;
    private final InstallmentSchedule installmentSchedule;

    public PaymentServiceImpl(
            PaymentRepository paymentRepository,
            InvoiceRepository invoiceRepository,
            CurrentUserProvider currentUserProvider,
            Clock clock,
            InstallmentSchedule installmentSchedule) {
        this.paymentRepository = paymentRepository;
        this.invoiceRepository = invoiceRepository;
        this.currentUserProvider = currentUserProvider;
        this.clock = clock;
        this.installmentSchedule = installmentSchedule;
    }

    /**
     * The invoice row stays locked from the "how much is already paid?" read to
     * the commit, so simultaneous payments are processed one after another.
     */
    @Override
    @Transactional
    public PaymentResponse recordPayment(Long invoiceId, PaymentRequest request) {
        Invoice invoice = lockInvoice(invoiceId);
        String key = IdempotencyKeys.normalise(request.getIdempotencyKey());

        Optional<Payment> replay = findByKey(key);
        if (replay.isPresent()) {
            return toResponse(requireSamePayment(replay.get(), invoiceId, request), invoice);
        }

        if (invoice.getStatus() == InvoiceStatus.CANCELLED) {
            throw new InvoiceCancelledException(invoiceId);
        }
        if (request.getPaidDate().isAfter(LocalDate.now(clock))) {
            throw ApiException.badRequest("paidDate cannot be in the future");
        }

        BigDecimal totalAfterThisPayment = sumPayments(invoiceId).add(request.getAmount());

        // compareTo, not equals - BigDecimal.equals() also checks scale, so
        // 500.00 and 500.0 would be "unequal" even though they're the same
        // amount of money.
        if (totalAfterThisPayment.compareTo(invoice.netAmount()) > 0) {
            throw new PaymentExceedsInvoiceAmountException(invoiceId, totalAfterThisPayment, invoice.netAmount());
        }

        Payment payment = new Payment();
        payment.setInvoice(invoice);
        payment.setAmount(request.getAmount());
        payment.setPaidDate(request.getPaidDate());
        payment.setMethod(request.getMethod());
        payment.setReference(request.getReference());
        payment.setIdempotencyKey(key);
        payment.setRecordedBy(currentUserProvider.getUserIdOrNull());
        Payment saved = paymentRepository.save(payment);

        applyPaidTotal(invoice, totalAfterThisPayment);
        return toResponse(saved, invoice);
    }

    /** Money recorded by mistake is cancelled out by a new negative row; nothing is erased. */
    @Override
    @Transactional
    public PaymentResponse reversePayment(Long invoiceId, Long paymentId, ReversalRequest request) {
        Invoice invoice = lockInvoice(invoiceId);
        String key = IdempotencyKeys.normalise(request.getIdempotencyKey());

        Optional<Payment> replay = findByKey(key);
        if (replay.isPresent()) {
            Payment earlier = replay.get();
            boolean sameRequest = earlier.getKind() == PaymentKind.REVERSAL
                    && Objects.equals(earlier.getReversedPaymentId(), paymentId)
                    && earlier.getInvoice().getId().equals(invoiceId)
                    && (request.getAmount() == null
                            || earlier.getAmount().negate().compareTo(request.getAmount()) == 0);
            if (!sameRequest) {
                throw IdempotencyKeys.reused();
            }
            return toResponse(earlier, invoice);
        }

        Payment original = paymentRepository.findById(paymentId)
                .filter(payment -> payment.getInvoice().getId().equals(invoiceId))
                .orElseThrow(() -> new PaymentNotFoundException(paymentId));
        if (original.getKind() == PaymentKind.REVERSAL) {
            throw ApiException.conflict("A reversal cannot itself be reversed; record a new payment instead");
        }

        List<Payment> rows = paymentRepository.findByInvoiceId(invoiceId);
        BigDecimal alreadyReversed = rows.stream()
                .filter(row -> paymentId.equals(row.getReversedPaymentId()))
                .map(Payment::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .negate();
        BigDecimal remaining = original.getAmount().subtract(alreadyReversed);
        if (remaining.signum() <= 0) {
            throw ApiException.conflict("This payment has already been fully reversed");
        }
        BigDecimal amount = request.getAmount() != null ? request.getAmount() : remaining;
        if (amount.compareTo(remaining) > 0) {
            throw ApiException.conflict("Only " + remaining + " of this payment is left to reverse");
        }

        Payment reversal = new Payment();
        reversal.setInvoice(invoice);
        reversal.setKind(PaymentKind.REVERSAL);
        reversal.setReversedPaymentId(paymentId);
        reversal.setAmount(amount.negate());
        reversal.setPaidDate(LocalDate.now(clock));
        reversal.setMethod(original.getMethod());
        reversal.setReason(request.getReason());
        reversal.setIdempotencyKey(key);
        reversal.setRecordedBy(currentUserProvider.getUserIdOrNull());
        BigDecimal totalBefore = sum(rows);
        Payment saved = paymentRepository.save(reversal);

        applyPaidTotal(invoice, totalBefore.subtract(amount));
        return toResponse(saved, invoice);
    }

    @Override
    @Transactional(readOnly = true)
    public List<PaymentResponse> getPaymentsForInvoice(Long invoiceId) {
        Invoice invoice = invoiceRepository.findById(invoiceId)
                .orElseThrow(() -> new InvoiceNotFoundException(invoiceId));
        InvoiceAccessPolicy.assertCanView(currentUserProvider, invoice);

        return paymentRepository.findByInvoiceId(invoiceId).stream()
                .sorted(Comparator.comparing(Payment::getId, Comparator.nullsLast(Comparator.naturalOrder())))
                .map(payment -> toResponse(payment, invoice))
                .toList();
    }

    //   ========================= Private Helper Methods ========================

    private Invoice lockInvoice(Long invoiceId) {
        return invoiceRepository.findByIdForUpdate(invoiceId)
                .orElseThrow(() -> new InvoiceNotFoundException(invoiceId));
    }

    private Optional<Payment> findByKey(String key) {
        return key == null ? Optional.empty() : paymentRepository.findByIdempotencyKey(key);
    }

    private Payment requireSamePayment(Payment earlier, Long invoiceId, PaymentRequest request) {
        boolean same = earlier.getKind() == PaymentKind.PAYMENT
                && earlier.getInvoice().getId().equals(invoiceId)
                && earlier.getAmount().compareTo(request.getAmount()) == 0
                && earlier.getPaidDate().equals(request.getPaidDate())
                && earlier.getMethod() == request.getMethod()
                && Objects.equals(earlier.getReference(), request.getReference());
        if (!same) {
            throw IdempotencyKeys.reused();
        }
        return earlier;
    }

    private void applyPaidTotal(Invoice invoice, BigDecimal paidTotal) {
        invoice.setPaidAmount(paidTotal);
        installmentSchedule.refreshDueDate(invoice);
        invoice.recalculateStatus(LocalDate.now(clock));
        invoiceRepository.save(invoice);
    }

    private BigDecimal sumPayments(Long invoiceId) {
        return sum(paymentRepository.findByInvoiceId(invoiceId));
    }

    private BigDecimal sum(List<Payment> payments) {
        return payments.stream()
                .map(Payment::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private PaymentResponse toResponse(Payment payment, Invoice invoice) {
        PaymentResponse response = new PaymentResponse();
        response.setId(payment.getId());
        response.setInvoiceId(invoice.getId());
        response.setReceiptNumber(ReceiptNumbers.of(payment));
        response.setKind(payment.getKind());
        response.setAmount(payment.getAmount());
        response.setPaidDate(payment.getPaidDate());
        response.setMethod(payment.getMethod());
        response.setReference(payment.getReference());
        response.setReversedPaymentId(payment.getReversedPaymentId());
        response.setReason(payment.getReason());
        response.setRecordedBy(payment.getRecordedBy());
        response.setCreatedAt(payment.getCreatedAt());
        response.setInvoiceBalance(invoice.balance());
        response.setCurrentInvoiceStatus(invoice.getStatus());
        return response;
    }
}
