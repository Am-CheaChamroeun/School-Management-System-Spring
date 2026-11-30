package school_management_system.com.school_management_system.assignment;

import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Finds files that no attachment points to. Uploads already tidy up after
 * themselves; these are left only when the application stops half way or a delete
 * fails. Deleting is opt-in, because a directory shared with another database
 * would look full of orphans.
 */
@Component
public class OrphanFileCleanup {

    /** Young files may belong to an upload whose row is not committed yet. */
    private static final Duration MINIMUM_AGE = Duration.ofHours(24);
    private static final int BATCH = 500;
    private static final Logger log = LoggerFactory.getLogger(OrphanFileCleanup.class);

    private final FileStorage storage;
    private final AttachmentRepository repository;
    private final Clock clock;
    private final boolean delete;

    public OrphanFileCleanup(FileStorage storage, AttachmentRepository repository, Clock clock,
            @Value("${app.files.orphan-cleanup}") boolean delete) {
        this.storage = storage;
        this.repository = repository;
        this.clock = clock;
        this.delete = delete;
    }

    /** Returns the orphaned keys, having deleted them when that is switched on. */
    @Scheduled(cron = "0 30 3 * * *", zone = "${app.time-zone:}")
    public List<String> run() {
        List<String> candidates = storage.keysWrittenBefore(clock.instant().minus(MINIMUM_AGE));
        List<String> orphans = new ArrayList<>();
        for (int start = 0; start < candidates.size(); start += BATCH) {
            List<String> batch = candidates.subList(start, Math.min(start + BATCH, candidates.size()));
            List<String> unknown = new ArrayList<>(batch);
            unknown.removeAll(repository.findStoredKeys(batch));
            orphans.addAll(unknown);
        }
        if (orphans.isEmpty()) {
            return orphans;
        }
        if (delete) {
            orphans.forEach(storage::delete);
            log.info("Removed {} orphaned files", orphans.size());
        } else {
            log.warn("{} stored files belong to no attachment; set app.files.orphan-cleanup=true to remove them",
                    orphans.size());
        }
        return orphans;
    }
}
