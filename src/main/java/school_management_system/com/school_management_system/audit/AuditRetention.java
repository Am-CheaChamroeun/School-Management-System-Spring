package school_management_system.com.school_management_system.audit;

import java.time.Clock;
import java.time.LocalDateTime;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Deletes audit entries that are older than the school wants to keep. Off unless
 * a period is configured. Only the audit log is affected: grade, payment and
 * lifecycle histories are kept in their own tables.
 */
@Component
public class AuditRetention {

    /** A shorter setting is more likely a typing mistake than a policy. */
    static final int SHORTEST_DAYS = 90;

    private static final Logger log = LoggerFactory.getLogger(AuditRetention.class);

    private final AuditEntryRepository repository;
    private final Clock clock;
    private final int retentionDays;

    public AuditRetention(AuditEntryRepository repository, Clock clock,
            @Value("${app.audit.retention-days}") int retentionDays) {
        if (retentionDays != 0 && retentionDays < SHORTEST_DAYS) {
            throw new IllegalStateException(
                    "app.audit.retention-days must be 0 (keep forever) or at least " + SHORTEST_DAYS);
        }
        this.repository = repository;
        this.clock = clock;
        this.retentionDays = retentionDays;
    }

    @Scheduled(cron = "0 0 3 * * *", zone = "${app.time-zone:}")
    @Transactional
    public void deleteExpired() {
        if (retentionDays == 0) {
            return;
        }
        int removed = repository.deleteOlderThan(LocalDateTime.now(clock).minusDays(retentionDays));
        if (removed > 0) {
            log.info("Removed {} audit entries older than {} days", removed, retentionDays);
        }
    }
}
