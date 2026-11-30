package school_management_system.com.school_management_system.examsession;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import school_management_system.com.school_management_system.academicyear.AcademicYearGuard;
import school_management_system.com.school_management_system.classroom.ClassRoom;
import school_management_system.com.school_management_system.classroom.ClassRoomNotFoundException;
import school_management_system.com.school_management_system.classroom.ClassRoomRepository;
import school_management_system.com.school_management_system.common.exception.ApiException;
import school_management_system.com.school_management_system.common.scheduling.JobLocks;
import school_management_system.com.school_management_system.common.security.CurrentUserProvider;
import school_management_system.com.school_management_system.examperiod.ExamPeriod;
import school_management_system.com.school_management_system.examperiod.ExamPeriodNotFoundException;
import school_management_system.com.school_management_system.examperiod.ExamPeriodRepository;
import school_management_system.com.school_management_system.holiday.HolidayRepository;
import school_management_system.com.school_management_system.leave.TeacherAvailability;
import school_management_system.com.school_management_system.room.Room;
import school_management_system.com.school_management_system.room.RoomRepository;
import school_management_system.com.school_management_system.room.RoomResponse;
import school_management_system.com.school_management_system.student.Student;
import school_management_system.com.school_management_system.student.StudentRepository;
import school_management_system.com.school_management_system.subject.Subject;
import school_management_system.com.school_management_system.subject.SubjectNotFoundException;
import school_management_system.com.school_management_system.subject.SubjectRepository;
import school_management_system.com.school_management_system.subject.TeacherSummary;
import school_management_system.com.school_management_system.teacher.SubjectSummary;
import school_management_system.com.school_management_system.teacher.Teacher;
import school_management_system.com.school_management_system.teacher.TeacherNotFoundException;
import school_management_system.com.school_management_system.teacher.TeacherRepository;
import school_management_system.com.school_management_system.timetable.ClassRoomSummary;

@Service
public class ExamSessionServiceImpl implements ExamSessionService {

    private final ExamSessionRepository examSessionRepository;
    private final ExamPeriodRepository examPeriodRepository;
    private final SubjectRepository subjectRepository;
    private final ClassRoomRepository classRoomRepository;
    private final RoomRepository roomRepository;
    private final TeacherRepository teacherRepository;
    private final StudentRepository studentRepository;
    private final HolidayRepository holidayRepository;
    private final AcademicYearGuard academicYearGuard;
    private final CurrentUserProvider currentUserProvider;
    private final TeacherAvailability teacherAvailability;
    private final List<ExamClashRule> clashRules;

    public ExamSessionServiceImpl(
            ExamSessionRepository examSessionRepository,
            ExamPeriodRepository examPeriodRepository,
            SubjectRepository subjectRepository,
            ClassRoomRepository classRoomRepository,
            RoomRepository roomRepository,
            TeacherRepository teacherRepository,
            StudentRepository studentRepository,
            HolidayRepository holidayRepository,
            AcademicYearGuard academicYearGuard,
            CurrentUserProvider currentUserProvider,
            TeacherAvailability teacherAvailability,
            List<ExamClashRule> clashRules) {
        this.examSessionRepository = examSessionRepository;
        this.examPeriodRepository = examPeriodRepository;
        this.subjectRepository = subjectRepository;
        this.classRoomRepository = classRoomRepository;
        this.roomRepository = roomRepository;
        this.teacherRepository = teacherRepository;
        this.studentRepository = studentRepository;
        this.holidayRepository = holidayRepository;
        this.academicYearGuard = academicYearGuard;
        this.currentUserProvider = currentUserProvider;
        this.teacherAvailability = teacherAvailability;
        this.clashRules = clashRules;
    }

    @Override
    @Transactional(readOnly = true)
    public List<ExamSessionResponse> getAll(Long examPeriodId) {
        List<ExamSession> sessions = examPeriodId != null
                ? examSessionRepository.findByExamPeriod_IdOrderByExamDateAscStartTimeAscIdAsc(examPeriodId)
                : examSessionRepository.findAllByOrderByExamDateAscStartTimeAscIdAsc();
        Set<Long> ownClassRoomIds = ownClassRoomIds();
        return sessions.stream()
                .filter(session -> ownClassRoomIds == null
                        || ownClassRoomIds.contains(session.getClassRoom().getId()))
                .map(this::toResponse)
                .toList();
    }

    @Override
    @Transactional
    public ExamSessionResponse create(ExamSessionRequest request) {
        return save(new ExamSession(), request);
    }

    @Override
    @Transactional
    public ExamSessionResponse update(Long id, ExamSessionRequest request) {
        ExamSession session = find(id);
        academicYearGuard.assertOpen(session.getExamPeriod().getTerm());
        return save(session, request);
    }

    @Override
    @Transactional
    public void delete(Long id) {
        ExamSession session = find(id);
        academicYearGuard.assertOpen(session.getExamPeriod().getTerm());
        examSessionRepository.delete(session);
    }

    //   ========================= Private Helper Methods ========================

    private ExamSessionResponse save(ExamSession session, ExamSessionRequest request) {
        // So that two bookings of the same room cannot both pass the capacity check.
        examSessionRepository.acquireLock(JobLocks.SCHEDULE);
        ExamPeriod period = examPeriodRepository.findById(request.examPeriodId())
                .orElseThrow(() -> new ExamPeriodNotFoundException(request.examPeriodId()));
        academicYearGuard.assertOpen(period.getTerm());
        LocalDate date = request.examDate();
        if (date.isBefore(period.getStartDate()) || date.isAfter(period.getEndDate())) {
            throw ApiException.badRequest("The date is outside the exam period (" + period.getStartDate()
                    + " to " + period.getEndDate() + ")");
        }
        if (holidayRepository.existsByStartDateLessThanEqualAndEndDateGreaterThanEqual(date, date)) {
            throw ApiException.badRequest("An exam cannot be held on a holiday");
        }
        if (!request.endTime().isAfter(request.startTime())) {
            throw ApiException.badRequest("endTime must be after startTime");
        }
        Subject subject = subjectRepository.findById(request.subjectId())
                .orElseThrow(() -> new SubjectNotFoundException(request.subjectId()));
        ClassRoom classRoom = classRoomRepository.findById(request.classRoomId())
                .orElseThrow(() -> new ClassRoomNotFoundException(request.classRoomId()));
        Room room = roomRepository.findById(request.roomId())
                .orElseThrow(() -> ApiException.notFound("Room " + request.roomId() + " was not found"));
        long students = studentRepository.countByClassRoom_Id(classRoom.getId());
        if (students > room.getCapacity()) {
            throw ApiException.conflict("Room " + room.getName() + " holds " + room.getCapacity()
                    + ", but the class has " + students + " students");
        }
        Teacher invigilator = null;
        if (request.invigilatorId() != null) {
            invigilator = teacherRepository.findById(request.invigilatorId())
                    .orElseThrow(() -> new TeacherNotFoundException(request.invigilatorId()));
        }

        if (invigilator != null) {
            teacherAvailability.assertNotOnLeave(invigilator.getId(), date);
        }
        ExamSession proposed = new ExamSession();
        proposed.setClassRoom(classRoom);
        proposed.setRoom(room);
        proposed.setInvigilator(invigilator);
        proposed.setExamDate(date);
        proposed.setStartTime(request.startTime());
        proposed.setEndTime(request.endTime());
        clashRules.forEach(rule -> rule.assertFree(proposed));

        session.setExamPeriod(period);
        session.setSubject(subject);
        session.setClassRoom(classRoom);
        session.setRoom(room);
        session.setInvigilator(invigilator);
        session.setExamDate(date);
        session.setStartTime(request.startTime());
        session.setEndTime(request.endTime());
        // Flushed now so that the database's double-booking rules are reported here.
        return toResponse(examSessionRepository.saveAndFlush(session));
    }

    private ExamSession find(Long id) {
        return examSessionRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("Exam session " + id + " was not found"));
    }

    /** Null means no restriction. */
    private Set<Long> ownClassRoomIds() {
        Set<Long> studentIds;
        if (currentUserProvider.isStudent()) {
            studentIds = Set.of(currentUserProvider.getOwnStudentId());
        } else if (currentUserProvider.isParent()) {
            studentIds = currentUserProvider.getOwnStudentIds();
        } else {
            return null;
        }
        return studentRepository.findAllById(studentIds).stream()
                .map(Student::getClassRoom)
                .filter(Objects::nonNull)
                .map(ClassRoom::getId)
                .collect(Collectors.toSet());
    }

    private ExamSessionResponse toResponse(ExamSession session) {
        Teacher invigilator = session.getInvigilator();
        Room room = session.getRoom();
        return new ExamSessionResponse(
                session.getId(),
                session.getExamPeriod().getId(),
                session.getExamPeriod().getName(),
                new SubjectSummary(session.getSubject().getId(), session.getSubject().getName()),
                new ClassRoomSummary(session.getClassRoom().getId(), session.getClassRoom().getName()),
                new RoomResponse(room.getId(), room.getName(), room.getCapacity()),
                invigilator != null
                        ? new TeacherSummary(invigilator.getId(), invigilator.getFirstName(), invigilator.getLastName())
                        : null,
                session.getExamDate(),
                session.getStartTime(),
                session.getEndTime());
    }
}
