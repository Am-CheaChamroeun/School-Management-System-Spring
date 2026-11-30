package school_management_system.com.school_management_system.rollover;

import java.util.Collection;
import java.util.Set;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RolloverRecordRepository extends JpaRepository<RolloverRecord, Long> {

    @Query("select r.studentId from RolloverRecord r where r.cycle = :cycle and r.studentId in :studentIds")
    Set<Long> findProcessedStudentIds(@Param("cycle") String cycle, @Param("studentIds") Collection<Long> studentIds);

    /** Held until the transaction ends: rollovers run one at a time. */
    @Query(value = "select cast(pg_advisory_xact_lock(:key) as text)", nativeQuery = true)
    String acquireLock(@Param("key") long key);
}
