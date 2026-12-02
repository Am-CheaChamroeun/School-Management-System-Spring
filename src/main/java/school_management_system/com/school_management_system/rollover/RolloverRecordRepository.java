package school_management_system.com.school_management_system.rollover;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Set;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RolloverRecordRepository extends JpaRepository<RolloverRecord, Long> {

    @Query("select r.studentId from RolloverRecord r where r.cycle = :cycle and r.studentId in :studentIds")
    Set<Long> findProcessedStudentIds(@Param("cycle") String cycle, @Param("studentIds") Collection<Long> studentIds);

    /** Students moved under a calendar-year cycle within the given period. */
    @Query("""
            select r.studentId from RolloverRecord r
            where r.studentId in :studentIds and r.cycle not like 'AY-%'
              and r.executedAt >= :from and r.executedAt < :to
            """)
    Set<Long> findProcessedByCalendarCycle(@Param("studentIds") Collection<Long> studentIds,
            @Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    /** Held until the transaction ends: rollovers run one at a time. */
    @Query(value = "select cast(pg_advisory_xact_lock(:key) as text)", nativeQuery = true)
    String acquireLock(@Param("key") long key);
}
