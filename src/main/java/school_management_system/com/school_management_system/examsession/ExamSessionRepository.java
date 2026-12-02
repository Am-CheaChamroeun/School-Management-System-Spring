package school_management_system.com.school_management_system.examsession;

import java.time.LocalDate;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ExamSessionRepository extends JpaRepository<ExamSession, Long> {

    List<ExamSession> findByExamPeriod_IdOrderByExamDateAscStartTimeAscIdAsc(Long examPeriodId);

    List<ExamSession> findAllByOrderByExamDateAscStartTimeAscIdAsc();

    boolean existsByExamPeriod_Id(Long examPeriodId);

    List<ExamSession> findByExamDateBetween(LocalDate from, LocalDate to);

    List<ExamSession> findByExamDateGreaterThanEqualOrderByExamDateAscStartTimeAsc(LocalDate from);

    boolean existsByExamDateBetween(LocalDate from, LocalDate to);

    boolean existsByInvigilator_IdAndExamDateBetween(Long teacherId, LocalDate from, LocalDate to);

    /** Sessions of a period that would fall outside the given dates. */
    @Query("""
            select count(s) from ExamSession s
            where s.examPeriod.id = :periodId and (s.examDate < :start or s.examDate > :end)""")
    long countOutside(@Param("periodId") Long periodId, @Param("start") LocalDate start, @Param("end") LocalDate end);

    /** The most students any session in the room has to seat. */
    @Query(value = """
            select coalesce(max(n), 0) from (
                select count(st.id) as n from exam_sessions s
                join students st on st.class_room_id = s.class_room_id
                where s.room_id = :roomId and s.exam_date >= current_date
                group by s.id) as seats""", nativeQuery = true)
    long largestUpcomingSitting(@Param("roomId") Long roomId);

    @Query(value = "select cast(pg_advisory_xact_lock(:key) as text)", nativeQuery = true)
    String acquireLock(@Param("key") long key);
}
