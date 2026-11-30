package school_management_system.com.school_management_system.classroom;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import school_management_system.com.school_management_system.common.response.PageResponse;
import school_management_system.com.school_management_system.subject.TeacherSummary;
import school_management_system.com.school_management_system.teacher.Teacher;
import school_management_system.com.school_management_system.teacher.TeacherNotFoundException;
import school_management_system.com.school_management_system.teacher.TeacherRepository;

@Service
public class ClassRoomServiceImpl implements ClassRoomService {

    private final ClassRoomRepository classRoomRepository;
    private final TeacherRepository teacherRepository;

    public ClassRoomServiceImpl(ClassRoomRepository classRoomRepository, TeacherRepository teacherRepository) {
        this.classRoomRepository = classRoomRepository;
        this.teacherRepository = teacherRepository;
    }

    @Override
    public ClassRoomResponse create(ClassRoomRequest request) {
        ClassRoom classRoom = new ClassRoom();
        classRoom.setName(request.getName());
        classRoom.setGradeLevel(request.getGradeLevel());
        classRoom.setCapacity(request.getCapacity());
        classRoom.setHomeroomTeacher(resolveTeacher(request.getTeacherId()));

        ClassRoom saved = classRoomRepository.save(classRoom);
        return toResponse(saved);
    }

    @Override
    public ClassRoomResponse getById(Long id) {
        ClassRoom classRoom = classRoomRepository.findById(id)
                .orElseThrow(() -> new ClassRoomNotFoundException(id));
        return toResponse(classRoom);
    }

    @Override
    public PageResponse<ClassRoomResponse> getAll(int page, int size) {
        Page<ClassRoom> classRoomPage = classRoomRepository.findAll(PageRequest.of(page - 1, size));
        Page<ClassRoomResponse> responsePage = classRoomPage.map(this::toResponse);
        return PageResponse.from(responsePage);
    }

    @Override
    public ClassRoomResponse update(Long id, ClassRoomRequest request) {
        ClassRoom classRoom = classRoomRepository.findById(id)
                .orElseThrow(() -> new ClassRoomNotFoundException(id));

        classRoom.setName(request.getName());
        classRoom.setGradeLevel(request.getGradeLevel());
        classRoom.setCapacity(request.getCapacity());
        classRoom.setHomeroomTeacher(resolveTeacher(request.getTeacherId()));

        ClassRoom saved = classRoomRepository.save(classRoom);
        return toResponse(saved);
    }

    @Override
    public void delete(Long id) {
        classRoomRepository.deleteById(id);
    }

    //   ========================= Private Helper Methods ========================

    private Teacher resolveTeacher(Long teacherId) {
        if (teacherId == null) {
            return null;
        }
        return teacherRepository.findById(teacherId)
                .orElseThrow(() -> new TeacherNotFoundException(teacherId));
    }

    private ClassRoomResponse toResponse(ClassRoom classRoom) {
        ClassRoomResponse response = new ClassRoomResponse();
        response.setId(classRoom.getId());
        response.setName(classRoom.getName());
        response.setGradeLevel(classRoom.getGradeLevel());
        response.setCapacity(classRoom.getCapacity());

        Teacher homeroomTeacher = classRoom.getHomeroomTeacher();
        if (homeroomTeacher != null) {
            response.setHomeroomTeacher(
                    new TeacherSummary(homeroomTeacher.getId(), homeroomTeacher.getFirstName(), homeroomTeacher.getLastName()));
        }
        return response;
    }
}
