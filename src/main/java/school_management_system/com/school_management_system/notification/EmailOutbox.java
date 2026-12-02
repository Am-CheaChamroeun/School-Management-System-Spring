package school_management_system.com.school_management_system.notification;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Reliable email delivery. Callers only record what should be sent; a scheduled
 * job sends it and retries with growing gaps. Delivery is "at least once": if
 * the application stops between sending and recording that it sent, the message
 * goes out again.
 *
 * Never put secrets such as password reset links in here - the text is stored.
 */
@Service
public class EmailOutbox {

    private static final Logger log = LoggerFactory.getLogger(EmailOutbox.class);

    private static final int SUBJECT_LIMIT = 255;
    private static final int BODY_LIMIT = 4000;
    // How long a claimed message is reserved for the sender that claimed it.
    private static final Duration LEASE = Duration.ofMinutes(5);
    private static final Duration LONGEST_WAIT = Duration.ofHours(6);

    private final OutboxEmailRepository repository;
    private final EmailService emailService;
    private final TransactionTemplate transaction;
    private final Clock clock;
    private final int maxAttempts;
    private final int batchSize;

    public EmailOutbox(
            OutboxEmailRepository repository,
            EmailService emailService,
            PlatformTransactionManager transactionManager,
            Clock clock,
            @Value("${app.mail.outbox.max-attempts:5}") int maxAttempts,
            @Value("${app.mail.outbox.batch-size:20}") int batchSize) {
        this.repository = repository;
        this.emailService = emailService;
        this.transaction = new TransactionTemplate(transactionManager);
        this.clock = clock;
        this.maxAttempts = maxAttempts;
        this.batchSize = batchSize;
    }

    /** Joins the caller's transaction, so the email exists only if the change does. */
    @Transactional
    public void enqueue(String recipient, String subject, String body) {
        LocalDateTime now = LocalDateTime.now(clock);
        OutboxEmail email = new OutboxEmail();
        email.setRecipient(recipient);
        email.setSubject(limit(subject, SUBJECT_LIMIT));
        email.setBody(limit(body, BODY_LIMIT));
        email.setStatus(OutboxStatus.PENDING);
        email.setNextAttemptAt(now);
        email.setCreatedAt(now);
        repository.save(email);
    }

    /** Sends one batch of due messages. No database transaction is held while talking to the mail server. */
    public void sendDue() {
        for (OutboxEmail email : claimDue()) {
            try {
                emailService.send(email.getRecipient(), email.getSubject(), email.getBody());
                recordSent(email.getId());
            } catch (RuntimeException e) {
                recordFailure(email.getId(), e);
            }
        }
    }

    //   ========================= Private Helper Methods ========================

    private List<OutboxEmail> claimDue() {
        return transaction.execute(status -> {
            LocalDateTime now = LocalDateTime.now(clock);
            List<OutboxEmail> claimed = new ArrayList<>();
            for (OutboxEmail email : repository.lockDue(now, batchSize)) {
                if (email.getAttempts() >= maxAttempts) {
                    // Its last sender never reported back.
                    email.setStatus(OutboxStatus.FAILED);
                    continue;
                }
                email.setStatus(OutboxStatus.SENDING);
                email.setAttempts(email.getAttempts() + 1);
                email.setNextAttemptAt(now.plus(LEASE));
                claimed.add(email);
            }
            return claimed;
        });
    }

    private void recordSent(Long id) {
        transaction.executeWithoutResult(status -> repository.findById(id).ifPresent(email -> {
            email.setStatus(OutboxStatus.SENT);
            email.setSentAt(LocalDateTime.now(clock));
            email.setLastError(null);
            // The text has served its purpose and may hold personal details.
            email.setBody("");
        }));
    }

    private void recordFailure(Long id, RuntimeException cause) {
        transaction.executeWithoutResult(status -> repository.findById(id).ifPresent(email -> {
            boolean givingUp = email.getAttempts() >= maxAttempts;
            email.setStatus(givingUp ? OutboxStatus.FAILED : OutboxStatus.PENDING);
            email.setNextAttemptAt(LocalDateTime.now(clock).plus(waitAfter(email.getAttempts())));
            email.setLastError(cause.getClass().getSimpleName());
            if (givingUp) {
                log.error("Giving up on email {} after {} attempts ({})",
                        id, email.getAttempts(), cause.getClass().getSimpleName());
            } else {
                log.warn("Email {} not sent, attempt {} ({})",
                        id, email.getAttempts(), cause.getClass().getSimpleName());
            }
        }));
    }

    // 1, 4, 16, 64 minutes and so on, never more than six hours.
    static Duration waitAfter(int attempts) {
        Duration wait = Duration.ofMinutes(1L << Math.min(2 * Math.max(0, attempts - 1), 20));
        return wait.compareTo(LONGEST_WAIT) > 0 ? LONGEST_WAIT : wait;
    }

    private static String limit(String text, int length) {
        return text.length() <= length ? text : text.substring(0, length);
    }
}
