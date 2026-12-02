package school_management_system.com.school_management_system.schedule;

import java.time.LocalDate;

import org.springframework.stereotype.Component;

import school_management_system.com.school_management_system.classroom.ClassRoom;
import school_management_system.com.school_management_system.enrollment.Enrollment;

/** A substitute may record attendance for the lesson they cover, on that day only. */
@Component
public class SubstituteAccess {

    private final LessonChangeRepository changeRepository;

    public SubstituteAccess(LessonChangeRepository changeRepository) {
        this.changeRepository = changeRepository;
    }

    public boolean covers(Long teacherId, Enrollment enrollment, LocalDate date) {
        ClassRoom classRoom = enrollment.getStudent().getClassRoom();
        return classRoom != null && changeRepository.existsByTypeAndTeacher_IdAndClassRoom_IdAndSubject_IdAndNewDate(
                LessonChangeType.SUBSTITUTED, teacherId, classRoom.getId(), enrollment.getSubject().getId(), date);
    }
}
