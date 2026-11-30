package school_management_system.com.school_management_system.timetable;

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

    boolean existsByClassRoom_IdAndTeacher_Id(Long classRoomId, Long teacherId);

    boolean existsByClassRoom_IdAndTeacher_IdAndSubject_Id(Long classRoomId, Long teacherId, Long subjectId);
}
