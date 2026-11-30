package school_management_system.com.school_management_system.invoice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import org.springframework.security.access.AccessDeniedException;
import java.util.Set;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import school_management_system.com.school_management_system.common.security.CurrentUserProvider;
import school_management_system.com.school_management_system.student.Student;

@ExtendWith(MockitoExtension.class)
class PaymentServiceImplTest {

    @Mock
    private PaymentRepository paymentRepository;

    @Mock
    private InvoiceRepository invoiceRepository;

    @Mock
    private CurrentUserProvider currentUserProvider;

    @InjectMocks
    private PaymentServiceImpl paymentService;

    private Invoice invoice(Long id, BigDecimal amount, InvoiceStatus status) {
        Invoice invoice = new Invoice();
        invoice.setId(id);
        invoice.setDescription("Term 1 Tuition");
        invoice.setAmount(amount);
        invoice.setDueDate(LocalDate.of(2026, 11, 1));
        invoice.setStatus(status);
        return invoice;
    }

    private Payment existingPayment(Invoice invoice, BigDecimal amount) {
        Payment payment = new Payment();
        payment.setInvoice(invoice);
        payment.setAmount(amount);
        payment.setPaidDate(LocalDate.of(2026, 10, 1));
        payment.setMethod(PaymentMethod.CASH);
        return payment;
    }

    private PaymentRequest request(BigDecimal amount) {
        PaymentRequest request = new PaymentRequest();
        request.setAmount(amount);
        request.setPaidDate(LocalDate.of(2026, 10, 20));
        request.setMethod(PaymentMethod.BANK_TRANSFER);
        return request;
    }

    @Test
    void shouldThrowInvoiceNotFoundWhenInvoiceDoesNotExist() {
        when(invoiceRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> paymentService.recordPayment(999L, request(new BigDecimal("100.00"))))
                .isInstanceOf(InvoiceNotFoundException.class)
                .hasMessageContaining("999");
    }

    @Test
    void shouldThrowInvoiceCancelledWhenInvoiceIsCancelled() {
        Invoice invoice = invoice(1L, new BigDecimal("500.00"), InvoiceStatus.CANCELLED);
        when(invoiceRepository.findById(1L)).thenReturn(Optional.of(invoice));

        assertThatThrownBy(() -> paymentService.recordPayment(1L, request(new BigDecimal("100.00"))))
                .isInstanceOf(InvoiceCancelledException.class)
                .hasMessageContaining("1");
    }

    @Test
    void shouldThrowPaymentExceedsInvoiceAmountWhenOverpaying() {
        Invoice invoice = invoice(1L, new BigDecimal("500.00"), InvoiceStatus.UNPAID);
        when(invoiceRepository.findById(1L)).thenReturn(Optional.of(invoice));
        when(paymentRepository.findByInvoiceId(1L)).thenReturn(List.of());

        assertThatThrownBy(() -> paymentService.recordPayment(1L, request(new BigDecimal("500.01"))))
                .isInstanceOf(PaymentExceedsInvoiceAmountException.class);
    }

    @Test
    void shouldThrowPaymentExceedsInvoiceAmountWhenCombinedWithExistingPaymentsOverpays() {
        Invoice invoice = invoice(1L, new BigDecimal("500.00"), InvoiceStatus.PARTIALLY_PAID);
        when(invoiceRepository.findById(1L)).thenReturn(Optional.of(invoice));
        when(paymentRepository.findByInvoiceId(1L)).thenReturn(List.of(existingPayment(invoice, new BigDecimal("400.00"))));

        assertThatThrownBy(() -> paymentService.recordPayment(1L, request(new BigDecimal("150.00"))))
                .isInstanceOf(PaymentExceedsInvoiceAmountException.class);
    }

    @Test
    void shouldMarkInvoicePartiallyPaidWhenPaymentDoesNotCoverFullAmount() {
        Invoice invoice = invoice(1L, new BigDecimal("500.00"), InvoiceStatus.UNPAID);
        when(invoiceRepository.findById(1L)).thenReturn(Optional.of(invoice));
        when(paymentRepository.findByInvoiceId(1L)).thenReturn(List.of());
        when(paymentRepository.save(any(Payment.class))).thenAnswer(invocation -> invocation.getArgument(0));

        PaymentResponse result = paymentService.recordPayment(1L, request(new BigDecimal("200.00")));

        assertThat(result.getCurrentInvoiceStatus()).isEqualTo(InvoiceStatus.PARTIALLY_PAID);
        assertThat(invoice.getStatus()).isEqualTo(InvoiceStatus.PARTIALLY_PAID);
    }

    @Test
    void shouldMarkInvoicePaidWhenPaymentExactlyCoversRemainingAmount() {
        Invoice invoice = invoice(1L, new BigDecimal("500.00"), InvoiceStatus.PARTIALLY_PAID);
        when(invoiceRepository.findById(1L)).thenReturn(Optional.of(invoice));
        when(paymentRepository.findByInvoiceId(1L)).thenReturn(List.of(existingPayment(invoice, new BigDecimal("200.00"))));
        when(paymentRepository.save(any(Payment.class))).thenAnswer(invocation -> invocation.getArgument(0));

        PaymentResponse result = paymentService.recordPayment(1L, request(new BigDecimal("300.00")));

        assertThat(result.getCurrentInvoiceStatus()).isEqualTo(InvoiceStatus.PAID);
        assertThat(invoice.getStatus()).isEqualTo(InvoiceStatus.PAID);
    }

    @Test
    void shouldTreatDifferentlyScaledEqualAmountsAsFullyPaid() {
        // 500.0 vs 500.00 - must be treated as equal (compareTo), not
        // "unequal scale" the way BigDecimal.equals() would see it.
        Invoice invoice = invoice(1L, new BigDecimal("500.0"), InvoiceStatus.UNPAID);
        when(invoiceRepository.findById(1L)).thenReturn(Optional.of(invoice));
        when(paymentRepository.findByInvoiceId(1L)).thenReturn(List.of());
        when(paymentRepository.save(any(Payment.class))).thenAnswer(invocation -> invocation.getArgument(0));

        PaymentResponse result = paymentService.recordPayment(1L, request(new BigDecimal("500.00")));

        assertThat(result.getCurrentInvoiceStatus()).isEqualTo(InvoiceStatus.PAID);
    }

    @Test
    void shouldReturnPaymentsForInvoice() {
        Invoice invoice = invoice(1L, new BigDecimal("500.00"), InvoiceStatus.PARTIALLY_PAID);
        when(invoiceRepository.findById(1L)).thenReturn(Optional.of(invoice));
        when(paymentRepository.findByInvoiceId(1L)).thenReturn(List.of(existingPayment(invoice, new BigDecimal("200.00"))));

        List<PaymentResponse> result = paymentService.getPaymentsForInvoice(1L);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getAmount()).isEqualTo(new BigDecimal("200.00"));
    }

    @Test
    void shouldThrowInvoiceNotFoundWhenListingPaymentsForMissingInvoice() {
        when(invoiceRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> paymentService.getPaymentsForInvoice(999L))
                .isInstanceOf(InvoiceNotFoundException.class)
                .hasMessageContaining("999");
    }

    @Test
    void shouldDenyStudentAccessToAnotherStudentsPayments() {
        Invoice invoice = invoice(1L, new BigDecimal("500.00"), InvoiceStatus.PARTIALLY_PAID);
        Student student = new Student();
        student.setId(1L);
        invoice.setStudent(student);

        when(invoiceRepository.findById(1L)).thenReturn(Optional.of(invoice));
        when(currentUserProvider.isStudent()).thenReturn(true);
        when(currentUserProvider.getOwnStudentId()).thenReturn(2L);

        assertThatThrownBy(() -> paymentService.getPaymentsForInvoice(1L))
                .isInstanceOf(org.springframework.security.access.AccessDeniedException.class);
    }

    @Test
    void shouldDenyParentViewingPaymentsOnAnotherFamilysInvoice() {
        Student student = new Student();
        student.setId(2L);
        Invoice invoice = new Invoice();
        invoice.setId(1L);
        invoice.setStudent(student);
        when(invoiceRepository.findById(1L)).thenReturn(Optional.of(invoice));
        when(currentUserProvider.isParent()).thenReturn(true);
        when(currentUserProvider.getOwnStudentIds()).thenReturn(Set.of(1L));

        assertThatThrownBy(() -> paymentService.getPaymentsForInvoice(1L))
                .isInstanceOf(AccessDeniedException.class);
    }
}
