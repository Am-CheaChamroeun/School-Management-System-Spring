package school_management_system.com.school_management_system.attendancepolicy;

import java.time.LocalDateTime;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AttendanceAlertRepository extends JpaRepository<AttendanceAlert, Long> {

    /** Returns 1 the first time and 0 afterwards, also when two requests race. */
    @Modifying
    @Query(value = """
            insert into attendance_alerts (student_id, type, reference_key, created_at)
            values (:studentId, :type, :referenceKey, :createdAt)
            on conflict do nothing
            """, nativeQuery = true)
    int claim(@Param("studentId") Long studentId, @Param("type") String type,
            @Param("referenceKey") String referenceKey, @Param("createdAt") LocalDateTime createdAt);

    /** Held until the transaction ends, so one student's absences are counted one request at a time. */
    @Query(value = "select cast(pg_advisory_xact_lock(7100, cast(:studentId as int)) as text)", nativeQuery = true)
    String lockStudent(@Param("studentId") Long studentId);
}
