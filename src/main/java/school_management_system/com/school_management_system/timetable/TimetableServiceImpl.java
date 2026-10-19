package school_management_system.com.school_management_system.timetable;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import school_management_system.com.school_management_system.classroom.ClassRoom;
import school_management_system.com.school_management_system.classroom.ClassRoomNotFoundException;
import school_management_system.com.school_management_system.classroom.ClassRoomRepository;
import school_management_system.com.school_management_system.common.response.PageResponse;
import school_management_system.com.school_management_system.subject.Subject;
import school_management_system.com.school_management_system.subject.SubjectNotFoundException;
import school_management_system.com.school_management_system.subject.SubjectRepository;
import school_management_system.com.school_management_system.subject.TeacherSummary;
import school_management_system.com.school_management_system.teacher.SubjectSummary;
import school_management_system.com.school_management_system.teacher.Teacher;
import school_management_system.com.school_management_system.teacher.TeacherNotFoundException;
import school_management_system.com.school_management_system.teacher.TeacherRepository;

@Service
public class TimetableServiceImpl implements TimetableService {

    private final TimetableRepository timetableRepository;
    private final ClassRoomRepository classRoomRepository;
    private final SubjectRepository subjectRepository;
    private final TeacherRepository teacherRepository;

    public TimetableServiceImpl(
            TimetableRepository timetableRepository,
            ClassRoomRepository classRoomRepository,
            SubjectRepository subjectRepository,
            TeacherRepository teacherRepository) {
        this.timetableRepository = timetableRepository;
        this.classRoomRepository = classRoomRepository;
        this.subjectRepository = subjectRepository;
        this.teacherRepository = teacherRepository;
    }

    @Override
    public TimetableResponse create(TimetableRequest request) {
        Timetable timetable = new Timetable();
        applyRequest(timetable, request);

        Timetable saved = timetableRepository.save(timetable);
        return toResponse(saved);
    }

    @Override
    public TimetableResponse getById(Long id) {
        Timetable timetable = timetableRepository.findById(id)
                .orElseThrow(() -> new TimetableNotFoundException(id));
        return toResponse(timetable);
    }

    @Override
    public PageResponse<TimetableResponse> getAll(int page, int size) {
        Page<Timetable> timetablePage = timetableRepository.findAll(PageRequest.of(page - 1, size));
        Page<TimetableResponse> responsePage = timetablePage.map(this::toResponse);
        return PageResponse.from(responsePage);
    }

    @Override
    public TimetableResponse update(Long id, TimetableRequest request) {
        Timetable timetable = timetableRepository.findById(id)
                .orElseThrow(() -> new TimetableNotFoundException(id));

        applyRequest(timetable, request);

        Timetable saved = timetableRepository.save(timetable);
        return toResponse(saved);
    }

    @Override
    public void delete(Long id) {
        timetableRepository.deleteById(id);
    }

    private void applyRequest(Timetable timetable, TimetableRequest request) {
        timetable.setTitle(request.getTitle());
        timetable.setDayOfWeek(request.getDayOfWeek());
        timetable.setStartTime(request.getStartTime());
        timetable.setEndTime(request.getEndTime());
        timetable.setRoom(request.getRoom());
        timetable.setClassRoom(resolveClassRoom(request.getClassRoomId()));
        timetable.setSubject(resolveSubject(request.getSubjectId()));
        timetable.setTeacher(resolveTeacher(request.getTeacherId()));
    }

    private ClassRoom resolveClassRoom(Long classRoomId) {
        if (classRoomId == null) {
            return null;
        }
        return classRoomRepository.findById(classRoomId)
                .orElseThrow(() -> new ClassRoomNotFoundException(classRoomId));
    }

    private Subject resolveSubject(Long subjectId) {
        if (subjectId == null) {
            return null;
        }
        return subjectRepository.findById(subjectId)
                .orElseThrow(() -> new SubjectNotFoundException(subjectId));
    }

    private Teacher resolveTeacher(Long teacherId) {
        if (teacherId == null) {
            return null;
        }
        return teacherRepository.findById(teacherId)
                .orElseThrow(() -> new TeacherNotFoundException(teacherId));
    }

    private TimetableResponse toResponse(Timetable timetable) {
        TimetableResponse response = new TimetableResponse();
        response.setId(timetable.getId());
        response.setTitle(timetable.getTitle());
        response.setDayOfWeek(timetable.getDayOfWeek());
        response.setStartTime(timetable.getStartTime());
        response.setEndTime(timetable.getEndTime());
        response.setRoom(timetable.getRoom());

        ClassRoom classRoom = timetable.getClassRoom();
        if (classRoom != null) {
            response.setClassRoom(new ClassRoomSummary(classRoom.getId(), classRoom.getName()));
        }

        Subject subject = timetable.getSubject();
        if (subject != null) {
            response.setSubject(new SubjectSummary(subject.getId(), subject.getName()));
        }

        Teacher teacher = timetable.getTeacher();
        if (teacher != null) {
            response.setTeacher(new TeacherSummary(teacher.getId(), teacher.getFirstName(), teacher.getLastName()));
        }

        return response;
    }
}
