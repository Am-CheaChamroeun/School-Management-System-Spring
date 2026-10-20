package school_management_system.com.school_management_system.invoice;

import java.time.LocalDate;
import java.util.List;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class OverdueInvoiceScheduler {

    private static final List<InvoiceStatus> OVERDUE_ELIGIBLE_STATUSES =
            List.of(InvoiceStatus.UNPAID, InvoiceStatus.PARTIALLY_PAID);

    private final InvoiceRepository invoiceRepository;

    public OverdueInvoiceScheduler(InvoiceRepository invoiceRepository) {
        this.invoiceRepository = invoiceRepository;
    }

    @Scheduled(cron = "0 0 1 * * *")
    public void flagOverdueInvoices() {
        List<Invoice> overdue = invoiceRepository.findByStatusInAndDueDateBefore(
                OVERDUE_ELIGIBLE_STATUSES, LocalDate.now());

        overdue.forEach(invoice -> invoice.setStatus(InvoiceStatus.OVERDUE));
        invoiceRepository.saveAll(overdue);
    }
}
