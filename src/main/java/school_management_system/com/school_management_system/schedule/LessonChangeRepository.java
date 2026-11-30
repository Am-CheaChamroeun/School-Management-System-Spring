package school_management_system.com.school_management_system.schedule;

import java.time.LocalDate;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import school_management_system.com.school_management_system.schedule.LessonChange;

public interface LessonChangeRepository extends JpaRepository<LessonChange, Long> {

    /** Changes whose original or actual date falls in the range. */
    @Query("""
            select c from LessonChange c
            where c.lessonDate between :from and :to or c.newDate between :from and :to
            order by c.lessonDate, c.id""")
    List<LessonChange> findTouching(@Param("from") LocalDate from, @Param("to") LocalDate to);

    boolean existsByTimetable_IdAndLessonDate(Long timetableId, LocalDate lessonDate);

    boolean existsByTypeAndTeacher_IdAndClassRoom_IdAndSubject_IdAndNewDate(
            LessonChangeType type, Long teacherId, Long classRoomId, Long subjectId, LocalDate newDate);

    /** Held until the transaction ends. */
    @Query(value = "select cast(pg_advisory_xact_lock(:key) as text)", nativeQuery = true)
    String acquireLock(@Param("key") long key);
}
