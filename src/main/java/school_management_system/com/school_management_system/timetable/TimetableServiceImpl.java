package school_management_system.com.school_management_system.timetable;

import java.time.LocalTime;
import java.util.List;
import java.util.Objects;

import school_management_system.com.school_management_system.common.response.ListOrder;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.stereotype.Service;

import school_management_system.com.school_management_system.classroom.ClassRoom;
import school_management_system.com.school_management_system.classroom.ClassRoomNotFoundException;
import school_management_system.com.school_management_system.classroom.ClassRoomRepository;
import school_management_system.com.school_management_system.common.exception.ApiException;
import school_management_system.com.school_management_system.common.response.PageResponse;
import school_management_system.com.school_management_system.common.response.Paging;
import school_management_system.com.school_management_system.common.scheduling.JobLocks;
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
    private final List<TimetableChangeRule> changeRules;

    public TimetableServiceImpl(
            TimetableRepository timetableRepository,
            ClassRoomRepository classRoomRepository,
            SubjectRepository subjectRepository,
            TeacherRepository teacherRepository,
            List<TimetableChangeRule> changeRules) {
        this.timetableRepository = timetableRepository;
        this.classRoomRepository = classRoomRepository;
        this.subjectRepository = subjectRepository;
        this.teacherRepository = teacherRepository;
        this.changeRules = changeRules;
    }

    @Override
    @Transactional
    public TimetableResponse create(TimetableRequest request) {
        // Weekly slots, lesson changes and exams are checked against each other one at a time.
        timetableRepository.acquireLock(JobLocks.SCHEDULE);
        Timetable timetable = new Timetable();
        applyRequest(timetable, request);

        Timetable saved = timetableRepository.save(timetable);
        return toResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public TimetableResponse getById(Long id) {
        Timetable timetable = timetableRepository.findById(id)
                .orElseThrow(() -> new TimetableNotFoundException(id));
        return toResponse(timetable);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<TimetableResponse> getAll(int page, int size) {
        Page<Timetable> timetablePage = timetableRepository.findAll(Paging.of(page, size, Sort.by("id")));
        Page<TimetableResponse> responsePage = timetablePage.map(this::toResponse);
        return PageResponse.from(responsePage);
    }

    @Override
    @Transactional(readOnly = true)
    public List<TimetableResponse> getByTeacherId(Long teacherId) {
        if (!teacherRepository.existsById(teacherId)) {
            throw new TeacherNotFoundException(teacherId);
        }
        return timetableRepository.findByTeacherId(teacherId).stream()
                .map(this::toResponse)
                .sorted(ListOrder.by(TimetableResponse::getDayOfWeek, TimetableResponse::getStartTime))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<TimetableResponse> getByClassRoomId(Long classRoomId) {
        if (!classRoomRepository.existsById(classRoomId)) {
            throw new ClassRoomNotFoundException(classRoomId);
        }
        return timetableRepository.findByClassRoomId(classRoomId).stream()
                .map(this::toResponse)
                .sorted(ListOrder.by(TimetableResponse::getDayOfWeek, TimetableResponse::getStartTime))
                .toList();
    }

    @Override
    @Transactional
    public TimetableResponse update(Long id, TimetableRequest request) {
        timetableRepository.acquireLock(JobLocks.SCHEDULE);
        Timetable timetable = timetableRepository.findById(id)
                .orElseThrow(() -> new TimetableNotFoundException(id));
        if (moves(timetable, request)) {
            changeRules.forEach(rule -> rule.assertCanMove(id));
        }

        applyRequest(timetable, request);

        Timetable saved = timetableRepository.save(timetable);
        return toResponse(saved);
    }

    @Override
    @Transactional
    public void delete(Long id) {
        timetableRepository.acquireLock(JobLocks.SCHEDULE);
        changeRules.forEach(rule -> rule.assertCanMove(id));
        timetableRepository.deleteById(id);
    }

    //   ========================= Private Helper Methods ========================

    private void applyRequest(Timetable timetable, TimetableRequest request) {
        validateTimeRange(request);

        Subject subject = resolveSubject(request.getSubjectId());
        Teacher teacher = resolveTeacher(request.getTeacherId());
        ClassRoom classRoom = resolveClassRoom(request.getClassRoomId());
        validateTeacherTeachesSubject(teacher, subject);
        validateNoTeacherConflict(timetable, teacher, request);
        validateNoClassRoomConflict(timetable, classRoom, request);
        String room = request.getRoom() == null || request.getRoom().isBlank() ? null : request.getRoom().trim();
        validateNoRoomConflict(timetable, room, request);
        SlotBooking booking = new SlotBooking(timetable.getId(), request.getDayOfWeek(), request.getStartTime(),
                request.getEndTime(), request.getClassRoomId(), request.getTeacherId(), room);
        changeRules.forEach(rule -> rule.assertCanSave(booking));
        // An edited slot passes every check above, so the database enforces it too.
        timetable.setConflictExempt(false);

        timetable.setTitle(request.getTitle());
        timetable.setDayOfWeek(request.getDayOfWeek());
        timetable.setStartTime(request.getStartTime());
        timetable.setEndTime(request.getEndTime());
        timetable.setRoom(room);
        timetable.setClassRoom(classRoom);
        timetable.setSubject(subject);
        timetable.setTeacher(teacher);
    }

    // Title and room may change freely; anything that changes when or who does not.
    private boolean moves(Timetable slot, TimetableRequest request) {
        return slot.getDayOfWeek() != request.getDayOfWeek()
                || !Objects.equals(slot.getStartTime(), request.getStartTime())
                || !Objects.equals(slot.getEndTime(), request.getEndTime())
                || !Objects.equals(slot.getClassRoom() != null ? slot.getClassRoom().getId() : null,
                        request.getClassRoomId())
                || !Objects.equals(slot.getSubject() != null ? slot.getSubject().getId() : null,
                        request.getSubjectId())
                || !Objects.equals(slot.getTeacher() != null ? slot.getTeacher().getId() : null,
                        request.getTeacherId());
    }

    private void validateTimeRange(TimetableRequest request) {
        if (!request.getEndTime().isAfter(request.getStartTime())) {
            throw new InvalidTimeRangeException("endTime must be after startTime");
        }
    }

    private void validateTeacherTeachesSubject(Teacher teacher, Subject subject) {
        if (teacher == null || subject == null) {
            return;
        }
        boolean teachesSubject = teacher.getSubjects().stream()
                .anyMatch(s -> s.getId().equals(subject.getId()));
        if (!teachesSubject) {
            throw new TeacherNotQualifiedException(teacher.getId(), subject.getId());
        }
    }

    private void validateNoTeacherConflict(Timetable timetable, Teacher teacher, TimetableRequest request) {
        if (teacher == null) {
            return;
        }
        List<Timetable> sameDay = timetableRepository.findByTeacherIdAndDayOfWeek(teacher.getId(), request.getDayOfWeek());
        for (Timetable other : sameDay) {
            if (other.getId().equals(timetable.getId())) {
                continue;
            }
            if (overlaps(request.getStartTime(), request.getEndTime(), other.getStartTime(), other.getEndTime())) {
                throw new TeacherScheduleConflictException(
                        teacher.getId(), request.getDayOfWeek(), other.getStartTime(), other.getEndTime());
            }
        }
    }

    private void validateNoClassRoomConflict(Timetable timetable, ClassRoom classRoom, TimetableRequest request) {
        if (classRoom == null) {
            return;
        }
        List<Timetable> sameDay = timetableRepository.findByClassRoomIdAndDayOfWeek(classRoom.getId(), request.getDayOfWeek());
        for (Timetable other : sameDay) {
            if (other.getId().equals(timetable.getId())) {
                continue;
            }
            if (overlaps(request.getStartTime(), request.getEndTime(), other.getStartTime(), other.getEndTime())) {
                throw new ClassRoomScheduleConflictException(
                        classRoom.getId(), request.getDayOfWeek(), other.getStartTime(), other.getEndTime());
            }
        }
    }

    private void validateNoRoomConflict(Timetable timetable, String room, TimetableRequest request) {
        if (room == null) {
            return;
        }
        for (Timetable other : timetableRepository.findByDayAndRoom(request.getDayOfWeek(), room)) {
            if (!other.getId().equals(timetable.getId())
                    && overlaps(request.getStartTime(), request.getEndTime(), other.getStartTime(), other.getEndTime())) {
                throw ApiException.conflict("Room " + room + " is already booked on " + request.getDayOfWeek()
                        + " from " + other.getStartTime() + " to " + other.getEndTime());
            }
        }
    }

    private boolean overlaps(LocalTime startA, LocalTime endA, LocalTime startB, LocalTime endB) {
        return startA.isBefore(endB) && startB.isBefore(endA);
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
