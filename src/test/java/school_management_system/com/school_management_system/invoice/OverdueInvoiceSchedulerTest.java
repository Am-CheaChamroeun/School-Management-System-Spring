package school_management_system.com.school_management_system.invoice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class OverdueInvoiceSchedulerTest {

    @Mock
    private InvoiceRepository invoiceRepository;

    @InjectMocks
    private OverdueInvoiceScheduler scheduler;

    private Invoice invoice(Long id, InvoiceStatus status) {
        Invoice invoice = new Invoice();
        invoice.setId(id);
        invoice.setAmount(new BigDecimal("100.00"));
        invoice.setDueDate(LocalDate.of(2026, 1, 1));
        invoice.setStatus(status);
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
