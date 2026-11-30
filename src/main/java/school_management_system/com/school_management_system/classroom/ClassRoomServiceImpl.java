package school_management_system.com.school_management_system.classroom;

import school_management_system.com.school_management_system.lifecycle.LifecycleRecorder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.Sort;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;

import school_management_system.com.school_management_system.common.exception.ApiException;
import school_management_system.com.school_management_system.common.response.PageResponse;
import school_management_system.com.school_management_system.student.StudentRepository;
import school_management_system.com.school_management_system.common.response.Paging;
import school_management_system.com.school_management_system.subject.TeacherSummary;
import school_management_system.com.school_management_system.teacher.Teacher;
import school_management_system.com.school_management_system.teacher.TeacherNotFoundException;
import school_management_system.com.school_management_system.teacher.TeacherRepository;

@Service
public class ClassRoomServiceImpl implements ClassRoomService {

    private final ClassRoomRepository classRoomRepository;
    private final TeacherRepository teacherRepository;

    private final StudentRepository studentRepository;
    private final LifecycleRecorder recorder;

    public ClassRoomServiceImpl(
            ClassRoomRepository classRoomRepository,
            TeacherRepository teacherRepository,
            StudentRepository studentRepository,
            LifecycleRecorder recorder) {
        this.classRoomRepository = classRoomRepository;
        this.teacherRepository = teacherRepository;
        this.studentRepository = studentRepository;
        this.recorder = recorder;
    }

    @Override
    @Transactional
    public ClassRoomResponse create(ClassRoomRequest request) {
        ClassRoom classRoom = new ClassRoom();
        classRoom.setName(request.getName());
        classRoom.setGradeLevel(request.getGradeLevel());
        classRoom.setCapacity(request.getCapacity());
        classRoom.setHomeroomTeacher(resolveTeacher(request.getTeacherId()));

        ClassRoom saved = classRoomRepository.save(classRoom);
        recorder.homeroomChanged(saved, saved.getHomeroomTeacher());
        return toResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public ClassRoomResponse getById(Long id) {
        ClassRoom classRoom = classRoomRepository.findById(id)
                .orElseThrow(() -> new ClassRoomNotFoundException(id));
        return toResponse(classRoom);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<ClassRoomResponse> getAll(int page, int size) {
        Page<ClassRoom> classRoomPage = classRoomRepository.findAll(Paging.of(page, size, Sort.by("id")));
        Page<ClassRoomResponse> responsePage = classRoomPage.map(this::toResponse);
        return PageResponse.from(responsePage);
    }

    @Override
    @Transactional
    public ClassRoomResponse update(Long id, ClassRoomRequest request) {
        ClassRoom classRoom = classRoomRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ClassRoomNotFoundException(id));
        assertSeatsEveryone(classRoom, request.getCapacity());

        classRoom.setName(request.getName());
        classRoom.setGradeLevel(request.getGradeLevel());
        classRoom.setCapacity(request.getCapacity());
        classRoom.setHomeroomTeacher(resolveTeacher(request.getTeacherId()));

        ClassRoom saved = classRoomRepository.save(classRoom);
        recorder.homeroomChanged(saved, saved.getHomeroomTeacher());
        return toResponse(saved);
    }

    @Override
    @Transactional
    public void delete(Long id) {
        classRoomRepository.deleteById(id);
    }

    //   ========================= Private Helper Methods ========================

    // A class that is already over its limit can still be edited, just not shrunk further.
    private void assertSeatsEveryone(ClassRoom classRoom, Integer newCapacity) {
        boolean shrinking = newCapacity != null
                && (classRoom.getCapacity() == null || newCapacity < classRoom.getCapacity());
        if (!shrinking) {
            return;
        }
        long students = studentRepository.countByClassRoom_Id(classRoom.getId());
        if (students > newCapacity) {
            throw ApiException.conflict("Capacity cannot be below the " + students + " students already in this class");
        }
    }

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
