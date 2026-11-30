package school_management_system.com.school_management_system.notification;

import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Page;
import java.util.Optional;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OutboxEmailRepository extends JpaRepository<OutboxEmail, Long> {

    /**
     * Locks the next due rows. SKIP LOCKED lets a second application instance
     * take different rows instead of waiting for, or repeating, these ones.
     */
    @Query(value = """
            select * from email_outbox
            where status in ('PENDING', 'SENDING') and next_attempt_at <= :now
            order by next_attempt_at, id
            limit :batchSize
            for update skip locked
            """, nativeQuery = true)
    List<OutboxEmail> lockDue(@Param("now") LocalDateTime now, @Param("batchSize") int batchSize);

    Page<OutboxEmail> findByStatus(OutboxStatus status, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from OutboxEmail e where e.id = :id")
    Optional<OutboxEmail> findByIdForUpdate(@Param("id") Long id);
}
