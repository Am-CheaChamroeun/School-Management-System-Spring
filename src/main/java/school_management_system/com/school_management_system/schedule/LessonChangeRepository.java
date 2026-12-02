package school_management_system.com.school_management_system.schedule;

import java.time.LocalDate;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface LessonChangeRepository extends JpaRepository<LessonChange, Long> {

    /** Changes whose original or actual date falls in the range. */
    @Query("""
            select c from LessonChange c
            where c.lessonDate between :from and :to or c.newDate between :from and :to
            order by c.lessonDate, c.id""")
    List<LessonChange> findTouching(@Param("from") LocalDate from, @Param("to") LocalDate to);

    /** Changes still to be held on or after the date, leaving out cancellations. */
    @Query("""
            select c from LessonChange c
            where c.newDate >= :from
              and c.type <> school_management_system.com.school_management_system.schedule.LessonChangeType.CANCELLED
            order by c.newDate, c.id""")
    List<LessonChange> findHeldFrom(@Param("from") LocalDate from);

    @Query("""
            select count(c) > 0 from LessonChange c
            where c.timetable.id = :slotId and (c.lessonDate >= :today or c.newDate >= :today)""")
    boolean existsUpcomingForSlot(@Param("slotId") Long slotId, @Param("today") LocalDate today);

    boolean existsByTimetable_IdAndLessonDate(Long timetableId, LocalDate lessonDate);

    boolean existsByTypeAndTeacher_IdAndClassRoom_IdAndSubject_IdAndNewDate(
            LessonChangeType type, Long teacherId, Long classRoomId, Long subjectId, LocalDate newDate);

    /** Held until the transaction ends. */
    @Query(value = "select cast(pg_advisory_xact_lock(:key) as text)", nativeQuery = true)
    String acquireLock(@Param("key") long key);
}
