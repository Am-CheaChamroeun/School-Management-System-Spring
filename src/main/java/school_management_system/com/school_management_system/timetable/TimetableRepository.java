package school_management_system.com.school_management_system.timetable;

import java.time.DayOfWeek;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface TimetableRepository extends JpaRepository<Timetable, Long> {

    List<Timetable> findByTeacherIdAndDayOfWeek(Long teacherId, DayOfWeek dayOfWeek);

    List<Timetable> findByClassRoomIdAndDayOfWeek(Long classRoomId, DayOfWeek dayOfWeek);

    List<Timetable> findByTeacherId(Long teacherId);

    List<Timetable> findByClassRoomId(Long classRoomId);

    boolean existsByClassRoom_IdAndTeacher_Id(Long classRoomId, Long teacherId);
}
