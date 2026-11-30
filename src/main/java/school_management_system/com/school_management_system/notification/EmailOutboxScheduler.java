package school_management_system.com.school_management_system.notification;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class EmailOutboxScheduler {

    private final EmailOutbox emailOutbox;

    public EmailOutboxScheduler(EmailOutbox emailOutbox) {
        this.emailOutbox = emailOutbox;
    }

    @Scheduled(
            fixedDelayString = "${app.mail.outbox.poll-interval-ms:30000}",
            initialDelayString = "${app.mail.outbox.poll-interval-ms:30000}")
    public void deliverPendingEmail() {
        emailOutbox.sendDue();
    }
}
