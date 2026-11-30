package school_management_system.com.school_management_system.invoice;

import java.time.LocalDate;
import java.util.List;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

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

    public OverdueInvoiceScheduler(
            InvoiceRepository invoiceRepository,
            NotificationService notificationService,
            GuardianRepository guardianRepository) {
        this.invoiceRepository = invoiceRepository;
        this.notificationService = notificationService;
        this.guardianRepository = guardianRepository;
    }

    @Scheduled(cron = "0 0 1 * * *")
    public void flagOverdueInvoices() {
        List<Invoice> overdue = invoiceRepository.findByStatusInAndDueDateBefore(
                OVERDUE_ELIGIBLE_STATUSES, LocalDate.now());

        overdue.forEach(invoice -> invoice.setStatus(InvoiceStatus.OVERDUE));
        invoiceRepository.saveAll(overdue);

        overdue.forEach(this::notifyStudent);
        overdue.forEach(this::notifyGuardians);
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
        return "Invoice \"" + invoice.getDescription() + "\" (amount " + invoice.getAmount()
                + ") is now overdue. Due date was " + invoice.getDueDate() + ".";
    }
}
