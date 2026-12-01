package school_management_system.com.school_management_system.timetable;

import java.time.LocalDate;
import java.time.DayOfWeek;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TimetableRepository extends JpaRepository<Timetable, Long> {

    /** Held until the transaction ends. */
    @Query(value = "select cast(pg_advisory_xact_lock(:key) as text)", nativeQuery = true)
    String acquireLock(@Param("key") long key);

    List<Timetable> findByTeacherIdAndDayOfWeek(Long teacherId, DayOfWeek dayOfWeek);

    List<Timetable> findByClassRoomIdAndDayOfWeek(Long classRoomId, DayOfWeek dayOfWeek);

    List<Timetable> findByTeacherId(Long teacherId);

    List<Timetable> findByClassRoomId(Long classRoomId);

    /** Room names are compared ignoring case and surrounding spaces. */
    @Query("select t from Timetable t where t.dayOfWeek = :day and lower(trim(t.room)) = lower(trim(:room))")
    List<Timetable> findByDayAndRoom(@Param("day") DayOfWeek day, @Param("room") String room);

    /** Is the teacher timetabled for the class on that date? */
    @Query("""
            select count(t) > 0 from Timetable t
            where t.classRoom.id = :classRoomId and t.teacher.id = :teacherId
              and (t.validFrom is null or t.validFrom <= :date) and (t.validTo is null or t.validTo >= :date)
            """)
    boolean teachesClassOn(@Param("classRoomId") Long classRoomId, @Param("teacherId") Long teacherId,
            @Param("date") LocalDate date);

    /** The same, for one subject. */
    @Query("""
            select count(t) > 0 from Timetable t
            where t.classRoom.id = :classRoomId and t.teacher.id = :teacherId and t.subject.id = :subjectId
              and (t.validFrom is null or t.validFrom <= :date) and (t.validTo is null or t.validTo >= :date)
            """)
    boolean teachesSubjectToClassOn(@Param("classRoomId") Long classRoomId, @Param("teacherId") Long teacherId,
            @Param("subjectId") Long subjectId, @Param("date") LocalDate date);
}
