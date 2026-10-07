package school_management_system.com.school_management_system.student;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import school_management_system.com.school_management_system.classroom.ClassRoom;
import school_management_system.com.school_management_system.classroom.ClassRoomNotFoundException;
import school_management_system.com.school_management_system.classroom.ClassRoomRepository;
import school_management_system.com.school_management_system.common.response.PageResponse;

@Service
public class StudentServiceImpl implements StudentService {

    private final StudentRepository studentRepository;
    private final ClassRoomRepository classRoomRepository;

    public StudentServiceImpl(StudentRepository studentRepository, ClassRoomRepository classRoomRepository) {
        this.studentRepository = studentRepository;
        this.classRoomRepository = classRoomRepository;
    }

    @Override
    public StudentResponse create(StudentRequest request) {
        Student student = new Student();
        student.setFirstName(request.getFirstName());
        student.setLastName(request.getLastName());
        student.setEmail(request.getEmail());
        student.setDateOfBirth(request.getDateOfBirth());
        student.setPhoneNumber(request.getPhoneNumber());
        student.setClassRoom(resolveClassRoom(request.getClassRoomId()));

        Student saved = studentRepository.save(student);
        return toResponse(saved);
    }

    @Override
    public StudentResponse getById(Long id) {
        Student student = studentRepository.findById(id)
                .orElseThrow(() -> new StudentNotFoundException(id));
        return toResponse(student);
    }

    @Override
    public PageResponse<StudentResponse> getAll(int page, int size) {
        Page<Student> studentPage = studentRepository.findAll(PageRequest.of(page - 1, size));
        Page<StudentResponse> responsePage = studentPage.map(this::toResponse);
        return PageResponse.from(responsePage);
    }

    @Override
    public StudentResponse update(Long id, StudentRequest request) {
        Student student = studentRepository.findById(id)
                .orElseThrow(() -> new StudentNotFoundException(id));

        student.setFirstName(request.getFirstName());
        student.setLastName(request.getLastName());
        student.setEmail(request.getEmail());
        student.setDateOfBirth(request.getDateOfBirth());
        student.setPhoneNumber(request.getPhoneNumber());
        student.setClassRoom(resolveClassRoom(request.getClassRoomId()));

        Student saved = studentRepository.save(student);
        return toResponse(saved);
    }

    @Override
    public void delete(Long id) {
        studentRepository.deleteById(id);
    }

    private ClassRoom resolveClassRoom(Long classRoomId) {
        if (classRoomId == null) {
            return null;
        }
        return classRoomRepository.findById(classRoomId)
                .orElseThrow(() -> new ClassRoomNotFoundException(classRoomId));
    }

    private StudentResponse toResponse(Student student) {
        StudentResponse response = new StudentResponse();
        response.setId(student.getId());
        response.setFirstName(student.getFirstName());
        response.setLastName(student.getLastName());
        response.setEmail(student.getEmail());
        response.setDateOfBirth(student.getDateOfBirth());
        response.setPhoneNumber(student.getPhoneNumber());

        ClassRoom classRoom = student.getClassRoom();
        if (classRoom != null) {
            response.setClassRoom(new ClassRoomSummary(classRoom.getId(), classRoom.getName()));
        }
        return response;
    }
}
