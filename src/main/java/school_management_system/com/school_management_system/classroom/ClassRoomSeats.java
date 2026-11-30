package school_management_system.com.school_management_system.classroom;

import org.springframework.stereotype.Component;

import school_management_system.com.school_management_system.common.exception.ApiException;
import school_management_system.com.school_management_system.student.StudentRepository;

/** The one place that decides whether a classroom has room for another student. */
@Component
public class ClassRoomSeats {

    private final ClassRoomRepository classRoomRepository;
    private final StudentRepository studentRepository;

    public ClassRoomSeats(ClassRoomRepository classRoomRepository, StudentRepository studentRepository) {
        this.classRoomRepository = classRoomRepository;
        this.studentRepository = studentRepository;
    }

    /**
     * Locks the classroom until the transaction ends, so two students cannot take
     * the last seat at once, and returns it if there is a free seat.
     */
    public ClassRoom claim(Long classRoomId) {
        ClassRoom target = classRoomRepository.findByIdForUpdate(classRoomId)
                .orElseThrow(() -> new ClassRoomNotFoundException(classRoomId));
        if (target.getCapacity() != null
                && studentRepository.countByClassRoom_Id(classRoomId) >= target.getCapacity()) {
            throw ApiException.conflict("Classroom " + target.getName() + " is full ("
                    + target.getCapacity() + " students)");
        }
        return target;
    }
}
