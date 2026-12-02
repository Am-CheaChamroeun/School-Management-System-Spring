package school_management_system.com.school_management_system.finance;

import school_management_system.com.school_management_system.notification.NotificationCategory;
import school_management_system.com.school_management_system.notification.NotificationMutes;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import school_management_system.com.school_management_system.common.scheduling.JobLocks;
import school_management_system.com.school_management_system.guardian.Guardian;
import school_management_system.com.school_management_system.guardian.GuardianRepository;
import school_management_system.com.school_management_system.installment.Installment;
import school_management_system.com.school_management_system.installment.InstallmentLine;
import school_management_system.com.school_management_system.installment.InstallmentRepository;
import school_management_system.com.school_management_system.installment.InstallmentSchedule;
import school_management_system.com.school_management_system.invoice.Invoice;
import school_management_system.com.school_management_system.invoice.InvoiceRepository;
import school_management_system.com.school_management_system.notification.EmailOutbox;
import school_management_system.com.school_management_system.notification.NotificationService;
import school_management_system.com.school_management_system.notification.NotificationType;
import school_management_system.com.school_management_system.student.Student;

/**
 * Reminds students and parents shortly before money is due. An invoice with a
 * plan is reminded before each installment, because its due date moves along.
 */
@Component
public class PaymentReminders {

    private final InvoiceRepository invoiceRepository;
    private final InstallmentRepository installmentRepository;
    private final PaymentReminderRepository reminderRepository;
    private final GuardianRepository guardianRepository;
    private final NotificationService notificationService;
    private final EmailOutbox emailOutbox;
    private final Clock clock;
    private final int daysBefore;
    private final NotificationMutes mutes;

    public PaymentReminders(
            InvoiceRepository invoiceRepository,
            InstallmentRepository installmentRepository,
            PaymentReminderRepository reminderRepository,
            GuardianRepository guardianRepository,
            NotificationService notificationService,
            EmailOutbox emailOutbox,
            Clock clock,
            @Value("${app.finance.reminder-days-before:3}") int daysBefore,
            NotificationMutes mutes) {
        this.invoiceRepository = invoiceRepository;
        this.installmentRepository = installmentRepository;
        this.reminderRepository = reminderRepository;
        this.guardianRepository = guardianRepository;
        this.notificationService = notificationService;
        this.emailOutbox = emailOutbox;
        this.clock = clock;
        this.daysBefore = Math.max(0, daysBefore);
        this.mutes = mutes;
    }

    @Scheduled(cron = "0 30 7 * * *", zone = "${app.time-zone:}")
    @Transactional
    public int sendDue() {
        invoiceRepository.acquireJobLock(JobLocks.PAYMENT_REMINDERS);
        LocalDate today = LocalDate.now(clock);
        int sent = 0;
        for (Invoice invoice : invoiceRepository.findUnpaidDueBetween(today, today.plusDays(daysBefore))) {
            if (reminderRepository.claim(
                    invoice.getId(), invoice.getDueDate(), "DUE_SOON", LocalDateTime.now(clock)) == 1) {
                send(invoice, today);
                sent++;
            }
        }
        return sent;
    }

    private void send(Invoice invoice, LocalDate today) {
        List<Installment> plan =
                installmentRepository.findByInvoiceIdAndSupersededAtIsNullOrderBySequenceAsc(invoice.getId());
        BigDecimal amount = plan.isEmpty() ? invoice.balance()
                : InstallmentSchedule.lines(invoice, plan, today).stream()
                        .filter(line -> line.dueDate().equals(invoice.getDueDate()))
                        .map(InstallmentLine::remaining)
                        .reduce(BigDecimal.ZERO, BigDecimal::add);
        String message = "Reminder: " + amount.toPlainString() + " for \"" + invoice.getDescription()
                + "\" is due on " + invoice.getDueDate() + ".";
        // Descriptions are free text; the message column is limited.
        if (message.length() > 500) {
            message = message.substring(0, 500);
        }
        Student student = invoice.getStudent();
        if (student.getUser() != null) {
            notificationService.notify(student.getUser().getId(), NotificationType.PAYMENT_REMINDER, message);
        }
        for (Guardian guardian : guardianRepository.findByStudents_Id(student.getId())) {
            if (guardian.getUser() != null) {
                notificationService.notify(guardian.getUser().getId(), NotificationType.PAYMENT_REMINDER, message);
            }
            if (!mutes.isEmailMuted(guardian.getUser(), NotificationCategory.FINANCE)) {
                emailOutbox.enqueue(guardian.getEmail(), "Payment reminder", message);
            }
        }
    }
}
