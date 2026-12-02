package school_management_system.com.school_management_system.finance;

import java.time.LocalDate;
import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;

public interface FinanceReportService {

    @PreAuthorize("hasRole('ADMIN')")
    OutstandingReport getOutstanding(int page, int size);

    @PreAuthorize("hasRole('ADMIN')")
    byte[] exportOutstanding();

    @PreAuthorize("hasRole('ADMIN')")
    CollectionReport getCollections(LocalDate from, LocalDate to);

    @PreAuthorize("hasRole('ADMIN')")
    byte[] exportCollections(LocalDate from, LocalDate to);

    @PreAuthorize("hasRole('ADMIN')")
    RevenueReport getRevenue(LocalDate from, LocalDate to);

    /** Finds payments by the bank slip or receipt-book number typed when they were recorded. */
    @PreAuthorize("hasRole('ADMIN')")
    List<PaymentRecord> findByReference(String reference);

    @PreAuthorize("hasRole('ADMIN')")
    int sendReminders();
}
