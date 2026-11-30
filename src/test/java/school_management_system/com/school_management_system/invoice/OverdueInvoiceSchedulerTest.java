package school_management_system.com.school_management_system.invoice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.mockito.Spy;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import school_management_system.com.school_management_system.guardian.Guardian;
import school_management_system.com.school_management_system.guardian.GuardianRepository;
import school_management_system.com.school_management_system.notification.NotificationService;
import school_management_system.com.school_management_system.notification.NotificationType;
import school_management_system.com.school_management_system.student.Student;
import school_management_system.com.school_management_system.user.User;

@ExtendWith(MockitoExtension.class)
class OverdueInvoiceSchedulerTest {

    @Mock
    private InvoiceRepository invoiceRepository;

    @Mock
    private NotificationService notificationService;

    @Mock
    private GuardianRepository guardianRepository;

    @Spy
    private Clock clock = Clock.fixed(Instant.parse("2026-10-20T12:00:00Z"), ZoneOffset.UTC);

    @InjectMocks
    private OverdueInvoiceScheduler scheduler;

    private Invoice invoice(Long id, InvoiceStatus status) {
        Invoice invoice = new Invoice();
        invoice.setId(id);
        invoice.setAmount(new BigDecimal("100.00"));
        invoice.setDueDate(LocalDate.of(2026, 1, 1));
        invoice.setStatus(status);
        invoice.setDescription("Term fee");

        Student student = new Student();
        student.setId(id);
        invoice.setStudent(student);
        return invoice;
    }

    @Test
    void shouldFlagEveryInvoiceTheRepositoryReturnsAsOverdue() {
        Invoice unpaid = invoice(1L, InvoiceStatus.UNPAID);
        Invoice partiallyPaid = invoice(2L, InvoiceStatus.PARTIALLY_PAID);

        when(invoiceRepository.findByStatusInAndDueDateBefore(anyList(), any(LocalDate.class)))
                .thenReturn(List.of(unpaid, partiallyPaid));

        scheduler.flagOverdueInvoices();

        assertThat(unpaid.getStatus()).isEqualTo(InvoiceStatus.OVERDUE);
        assertThat(partiallyPaid.getStatus()).isEqualTo(InvoiceStatus.OVERDUE);
        verify(invoiceRepository).saveAll(List.of(unpaid, partiallyPaid));
    }

    @Test
    void shouldNotifyStudentsWithLinkedAccountsWhenInvoiceBecomesOverdue() {
        Invoice withAccount = invoice(1L, InvoiceStatus.UNPAID);
        User user = new User();
        user.setId(55L);
        withAccount.getStudent().setUser(user);

        Invoice withoutAccount = invoice(2L, InvoiceStatus.UNPAID);

        when(invoiceRepository.findByStatusInAndDueDateBefore(anyList(), any(LocalDate.class)))
                .thenReturn(List.of(withAccount, withoutAccount));

        scheduler.flagOverdueInvoices();

        verify(notificationService, org.mockito.Mockito.times(1)).notify(
                org.mockito.ArgumentMatchers.eq(55L),
                org.mockito.ArgumentMatchers.eq(NotificationType.INVOICE_OVERDUE),
                anyString());
    }

    @Test
    void shouldNotifyLinkedGuardiansWithAccountsWhenInvoiceBecomesOverdue() {
        Invoice overdueInvoice = invoice(1L, InvoiceStatus.UNPAID);

        User guardianUser = new User();
        guardianUser.setId(60L);

        Guardian guardianWithAccount = new Guardian();
        guardianWithAccount.setUser(guardianUser);

        Guardian guardianWithoutAccount = new Guardian();

        when(invoiceRepository.findByStatusInAndDueDateBefore(anyList(), any(LocalDate.class)))
                .thenReturn(List.of(overdueInvoice));
        when(guardianRepository.findByStudents_Id(1L))
                .thenReturn(List.of(guardianWithAccount, guardianWithoutAccount));

        scheduler.flagOverdueInvoices();

        verify(notificationService, org.mockito.Mockito.times(1)).notify(
                org.mockito.ArgumentMatchers.eq(60L),
                org.mockito.ArgumentMatchers.eq(NotificationType.INVOICE_OVERDUE),
                anyString());
    }

    @Test
    void shouldQueryOnlyUnpaidAndPartiallyPaidStatuses() {
        when(invoiceRepository.findByStatusInAndDueDateBefore(anyList(), any(LocalDate.class)))
                .thenReturn(List.of());

        scheduler.flagOverdueInvoices();

        ArgumentCaptor<List<InvoiceStatus>> statusesCaptor = ArgumentCaptor.forClass(List.class);
        verify(invoiceRepository).findByStatusInAndDueDateBefore(statusesCaptor.capture(), any(LocalDate.class));

        assertThat(statusesCaptor.getValue())
                .containsExactlyInAnyOrder(InvoiceStatus.UNPAID, InvoiceStatus.PARTIALLY_PAID);
    }

    @Test
    void shouldDoNothingWhenNoInvoicesAreOverdue() {
        when(invoiceRepository.findByStatusInAndDueDateBefore(anyList(), any(LocalDate.class)))
                .thenReturn(List.of());

        scheduler.flagOverdueInvoices();

        verify(invoiceRepository).saveAll(List.of());
    }
}
