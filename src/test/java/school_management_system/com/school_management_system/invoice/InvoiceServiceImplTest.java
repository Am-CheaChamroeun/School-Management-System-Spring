package school_management_system.com.school_management_system.invoice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import school_management_system.com.school_management_system.common.response.PageResponse;
import school_management_system.com.school_management_system.common.security.CurrentUserProvider;
import school_management_system.com.school_management_system.student.Student;
import school_management_system.com.school_management_system.student.StudentNotFoundException;
import school_management_system.com.school_management_system.student.StudentRepository;

@ExtendWith(MockitoExtension.class)
class InvoiceServiceImplTest {

    @Mock
    private InvoiceRepository invoiceRepository;

    @Mock
    private StudentRepository studentRepository;

    @Mock
    private PaymentRepository paymentRepository;

    @Mock
    private CurrentUserProvider currentUserProvider;

    @InjectMocks
    private InvoiceServiceImpl invoiceService;

    private Student student(Long id) {
        Student student = new Student();
        student.setId(id);
        student.setFirstName("Olivia");
        student.setLastName("Harris");
        return student;
    }

    private Invoice existingInvoice(Long id, InvoiceStatus status) {
        Invoice invoice = new Invoice();
        invoice.setId(id);
        invoice.setStudent(student(1L));
        invoice.setDescription("Term 1 Tuition");
        invoice.setAmount(new BigDecimal("500.00"));
        invoice.setDueDate(LocalDate.of(2026, 11, 1));
        invoice.setStatus(status);
        return invoice;
    }

    private InvoiceRequest request() {
        InvoiceRequest request = new InvoiceRequest();
        request.setStudentId(1L);
        request.setDescription("Term 1 Tuition");
        request.setAmount(new BigDecimal("500.00"));
        request.setDueDate(LocalDate.of(2026, 11, 1));
        return request;
    }

    @Test
    void shouldReturnInvoiceResponseWhenIdExists() {
        Invoice invoice = existingInvoice(1L, InvoiceStatus.UNPAID);

        when(invoiceRepository.findById(1L)).thenReturn(Optional.of(invoice));

        InvoiceResponse result = invoiceService.getById(1L);

        assertThat(result.getDescription()).isEqualTo("Term 1 Tuition");
        assertThat(result.getAmount()).isEqualTo(new BigDecimal("500.00"));
        assertThat(result.getStatus()).isEqualTo(InvoiceStatus.UNPAID);
        assertThat(result.getStudent().getId()).isEqualTo(1L);
    }

    @Test
    void shouldThrowInvoiceNotFoundWhenIdDoesNotExist() {
        when(invoiceRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> invoiceService.getById(999L))
                .isInstanceOf(InvoiceNotFoundException.class)
                .hasMessageContaining("999");
    }

    @Test
    void shouldDenyStudentAccessToAnotherStudentsInvoice() {
        Invoice invoice = existingInvoice(1L, InvoiceStatus.UNPAID);

        when(invoiceRepository.findById(1L)).thenReturn(Optional.of(invoice));
        when(currentUserProvider.isStudent()).thenReturn(true);
        when(currentUserProvider.getOwnStudentId()).thenReturn(2L);

        assertThatThrownBy(() -> invoiceService.getById(1L))
                .isInstanceOf(org.springframework.security.access.AccessDeniedException.class);
    }

    @Test
    void shouldScopeGetAllToOwnInvoicesForStudent() {
        Invoice invoice = existingInvoice(1L, InvoiceStatus.UNPAID);

        Page<Invoice> page = new PageImpl<>(List.of(invoice), PageRequest.of(0, 10), 1);
        when(currentUserProvider.isStudent()).thenReturn(true);
        when(currentUserProvider.getOwnStudentId()).thenReturn(1L);
        when(invoiceRepository.findByStudentId(1L, PageRequest.of(0, 10))).thenReturn(page);

        PageResponse<InvoiceResponse> result = invoiceService.getAll(1, 10);

        assertThat(result.getData()).hasSize(1);
        verify(invoiceRepository, never()).findAll(any(PageRequest.class));
    }

    @Test
    void shouldCreateInvoiceWithStatusForcedToUnpaid() {
        when(studentRepository.findById(1L)).thenReturn(Optional.of(student(1L)));
        when(invoiceRepository.save(any(Invoice.class))).thenAnswer(invocation -> invocation.getArgument(0));

        InvoiceResponse result = invoiceService.create(request());

        assertThat(result.getStatus()).isEqualTo(InvoiceStatus.UNPAID);
        assertThat(result.getDescription()).isEqualTo("Term 1 Tuition");
        assertThat(result.getStudent().getId()).isEqualTo(1L);
    }

    @Test
    void shouldThrowStudentNotFoundWhenCreatingWithInvalidStudentId() {
        InvoiceRequest request = request();
        request.setStudentId(999L);

        when(studentRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> invoiceService.create(request))
                .isInstanceOf(StudentNotFoundException.class)
                .hasMessageContaining("999");
    }

    @Test
    void shouldReturnPagedInvoices() {
        Invoice invoice = existingInvoice(1L, InvoiceStatus.UNPAID);

        Page<Invoice> page = new PageImpl<>(List.of(invoice), PageRequest.of(0, 10), 1);
        when(invoiceRepository.findAll(PageRequest.of(0, 10))).thenReturn(page);

        PageResponse<InvoiceResponse> result = invoiceService.getAll(1, 10);

        assertThat(result.getData()).hasSize(1);
        assertThat(result.getMetadata().getTotalElements()).isEqualTo(1);
    }

    @Test
    void shouldUpdateInvoiceWithoutChangingStatus() {
        Invoice invoice = existingInvoice(1L, InvoiceStatus.PARTIALLY_PAID);

        InvoiceRequest request = request();
        request.setDescription("Term 1 Tuition (corrected)");

        when(invoiceRepository.findById(1L)).thenReturn(Optional.of(invoice));
        when(studentRepository.findById(1L)).thenReturn(Optional.of(student(1L)));
        when(invoiceRepository.save(any(Invoice.class))).thenAnswer(invocation -> invocation.getArgument(0));

        InvoiceResponse result = invoiceService.update(1L, request);

        assertThat(result.getDescription()).isEqualTo("Term 1 Tuition (corrected)");
        assertThat(result.getStatus()).isEqualTo(InvoiceStatus.PARTIALLY_PAID);
    }

    @Test
    void shouldThrowStudentNotFoundWhenUpdatingWithInvalidStudentId() {
        Invoice invoice = existingInvoice(1L, InvoiceStatus.UNPAID);
        InvoiceRequest request = request();
        request.setStudentId(999L);

        when(invoiceRepository.findById(1L)).thenReturn(Optional.of(invoice));
        when(studentRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> invoiceService.update(1L, request))
                .isInstanceOf(StudentNotFoundException.class)
                .hasMessageContaining("999");
    }

    @Test
    void shouldDeleteInvoiceWithoutPayments() {
        when(invoiceRepository.existsById(1L)).thenReturn(true);
        when(paymentRepository.existsByInvoiceId(1L)).thenReturn(false);

        invoiceService.delete(1L);

        verify(invoiceRepository).deleteById(1L);
    }

    @Test
    void shouldThrowInvoiceNotFoundWhenDeletingMissingInvoice() {
        when(invoiceRepository.existsById(999L)).thenReturn(false);

        assertThatThrownBy(() -> invoiceService.delete(999L))
                .isInstanceOf(InvoiceNotFoundException.class)
                .hasMessageContaining("999");

        verify(invoiceRepository, never()).deleteById(any());
    }

    @Test
    void shouldThrowInvoiceHasPaymentsWhenDeletingInvoiceWithPayments() {
        when(invoiceRepository.existsById(1L)).thenReturn(true);
        when(paymentRepository.existsByInvoiceId(1L)).thenReturn(true);

        assertThatThrownBy(() -> invoiceService.delete(1L))
                .isInstanceOf(InvoiceHasPaymentsException.class)
                .hasMessageContaining("1");

        verify(invoiceRepository, never()).deleteById(any());
    }
}
