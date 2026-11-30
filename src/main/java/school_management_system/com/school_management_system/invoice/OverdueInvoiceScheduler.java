package school_management_system.com.school_management_system.invoice;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import school_management_system.com.school_management_system.common.scheduling.JobLocks;
import school_management_system.com.school_management_system.guardian.Guardian;
import school_management_system.com.school_management_system.guardian.GuardianRepository;
import school_management_system.com.school_management_system.notification.NotificationService;
import school_management_system.com.school_management_system.notification.NotificationType;
import school_management_system.com.school_management_system.student.Student;
import school_management_system.com.school_management_system.user.User;

@Component
public class OverdueInvoiceScheduler {

    private static final List<InvoiceStatus> OVERDUE_ELIGIBLE_STATUSES =
            List.of(InvoiceStatus.UNPAID, InvoiceStatus.PARTIALLY_PAID);

    private final InvoiceRepository invoiceRepository;
    private final NotificationService notificationService;
    private final GuardianRepository guardianRepository;
    private final Clock clock;

    public OverdueInvoiceScheduler(
            InvoiceRepository invoiceRepository,
            NotificationService notificationService,
            GuardianRepository guardianRepository,
            Clock clock) {
        this.invoiceRepository = invoiceRepository;
        this.notificationService = notificationService;
        this.guardianRepository = guardianRepository;
        this.clock = clock;
    }

    /**
     * Safe to run repeatedly: each invoice records when its reminder went out,
     * and the status change and the reminder commit together.
     */
    @Scheduled(cron = "0 0 1 * * *", zone = "${app.time-zone:}")
    @Transactional
    public void flagOverdueInvoices() {
        invoiceRepository.acquireJobLock(JobLocks.OVERDUE_INVOICES);

        List<Invoice> newlyOverdue = invoiceRepository.findByStatusInAndDueDateBefore(
                OVERDUE_ELIGIBLE_STATUSES, LocalDate.now(clock));
        newlyOverdue.forEach(invoice -> invoice.setStatus(InvoiceStatus.OVERDUE));
        invoiceRepository.saveAll(newlyOverdue);

        List<Invoice> toNotify = new ArrayList<>(newlyOverdue);
        invoiceRepository.findByStatusAndOverdueNotifiedAtIsNull(InvoiceStatus.OVERDUE).stream()
                .filter(invoice -> !toNotify.contains(invoice))
                .forEach(toNotify::add);

        toNotify.stream()
                .filter(invoice -> invoice.getOverdueNotifiedAt() == null)
                .forEach(invoice -> {
                    notifyStudent(invoice);
                    notifyGuardians(invoice);
                    invoice.setOverdueNotifiedAt(LocalDateTime.now(clock));
                });
    }

    //   ========================= Private Helper Methods ========================

    private void notifyStudent(Invoice invoice) {
        Student student = invoice.getStudent();
        User user = student.getUser();
        if (user == null) {
            return;
        }

        notificationService.notify(user.getId(), NotificationType.INVOICE_OVERDUE, overdueMessage(invoice));
    }

    private void notifyGuardians(Invoice invoice) {
        String message = overdueMessage(invoice);
        for (Guardian guardian : guardianRepository.findByStudents_Id(invoice.getStudent().getId())) {
            User user = guardian.getUser();
            if (user != null) {
                notificationService.notify(user.getId(), NotificationType.INVOICE_OVERDUE, message);
            }
        }
    }

    private String overdueMessage(Invoice invoice) {
        return "Invoice \"" + invoice.getDescription() + "\" (outstanding " + invoice.balance()
                + ") is now overdue. Due date was " + invoice.getDueDate() + ".";
    }
}
