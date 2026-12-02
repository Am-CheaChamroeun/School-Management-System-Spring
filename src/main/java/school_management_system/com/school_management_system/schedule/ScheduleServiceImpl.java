package school_management_system.com.school_management_system.schedule;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import school_management_system.com.school_management_system.classroom.ClassRoom;
import school_management_system.com.school_management_system.common.exception.ApiException;
import school_management_system.com.school_management_system.common.scheduling.JobLocks;
import school_management_system.com.school_management_system.common.security.CurrentUserProvider;
import school_management_system.com.school_management_system.enrollment.EnrollmentRepository;
import school_management_system.com.school_management_system.enrollment.EnrollmentStatus;
import school_management_system.com.school_management_system.enrollment.StudentSummary;
import school_management_system.com.school_management_system.examsession.ExamSession;
import school_management_system.com.school_management_system.examsession.ExamSessionRepository;
import school_management_system.com.school_management_system.leave.TeacherAvailability;
import school_management_system.com.school_management_system.notification.NotificationService;
import school_management_system.com.school_management_system.notification.NotificationType;
import school_management_system.com.school_management_system.student.Student;
import school_management_system.com.school_management_system.student.StudentRepository;
import school_management_system.com.school_management_system.subject.Subject;
import school_management_system.com.school_management_system.subject.TeacherSummary;
import school_management_system.com.school_management_system.teacher.SubjectSummary;
import school_management_system.com.school_management_system.teacher.Teacher;
import school_management_system.com.school_management_system.teacher.TeacherNotFoundException;
import school_management_system.com.school_management_system.teacher.TeacherRepository;
import school_management_system.com.school_management_system.timetable.ClassRoomSummary;
import school_management_system.com.school_management_system.timetable.TeacherNotQualifiedException;
import school_management_system.com.school_management_system.timetable.Timetable;
import school_management_system.com.school_management_system.timetable.TimetableNotFoundException;
import school_management_system.com.school_management_system.timetable.TimetableRepository;

@Service
public class ScheduleServiceImpl implements ScheduleService {

    private static final int MAX_DAYS = 31;

    private final LessonCalendar calendar;
    private final LessonChangeRepository changeRepository;
    private final TimetableRepository timetableRepository;
    private final TeacherRepository teacherRepository;
    private final StudentRepository studentRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final NotificationService notificationService;
    private final CurrentUserProvider currentUserProvider;
    private final Clock clock;
    private final TeacherAvailability teacherAvailability;
    private final ExamSessionRepository examSessionRepository;

    public ScheduleServiceImpl(
            LessonCalendar calendar,
            LessonChangeRepository changeRepository,
            TimetableRepository timetableRepository,
            TeacherRepository teacherRepository,
            StudentRepository studentRepository,
            EnrollmentRepository enrollmentRepository,
            NotificationService notificationService,
            CurrentUserProvider currentUserProvider,
            Clock clock,
            TeacherAvailability teacherAvailability,
            ExamSessionRepository examSessionRepository) {
        this.calendar = calendar;
        this.changeRepository = changeRepository;
        this.timetableRepository = timetableRepository;
        this.teacherRepository = teacherRepository;
        this.studentRepository = studentRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.notificationService = notificationService;
        this.currentUserProvider = currentUserProvider;
        this.clock = clock;
        this.teacherAvailability = teacherAvailability;
        this.examSessionRepository = examSessionRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public List<LessonResponse> getSchedule(LocalDate from, LocalDate to, Long classRoomId, Long teacherId) {
        if (to.isBefore(from) || from.plusDays(MAX_DAYS - 1L).isBefore(to)) {
            throw ApiException.badRequest("Choose a range of 1 to " + MAX_DAYS + " days");
        }
        Predicate<Lesson> visible = visibleToCaller();
        return calendar.between(from, to).stream()
                .filter(visible)
                .filter(lesson -> classRoomId == null
                        || lesson.classRoom() != null && classRoomId.equals(lesson.classRoom().getId()))
                .filter(lesson -> teacherId == null || teaches(lesson, teacherId))
                .map(this::toResponse)
                .toList();
    }

    @Override
    @Transactional
    public LessonResponse createChange(LessonChangeRequest request) {
        changeRepository.acquireLock(JobLocks.SCHEDULE);
        Timetable slot = timetableRepository.findById(request.timetableId())
                .orElseThrow(() -> new TimetableNotFoundException(request.timetableId()));
        LocalDate lessonDate = request.lessonDate();
        if (slot.getDayOfWeek() != lessonDate.getDayOfWeek()) {
            throw ApiException.badRequest("That lesson is held on " + slot.getDayOfWeek()
                    + ", not on " + lessonDate.getDayOfWeek());
        }
        if (!slot.isInForceOn(lessonDate)) {
            throw ApiException.badRequest("That slot is not in force on " + lessonDate);
        }
        if (calendar.isHoliday(lessonDate)) {
            throw ApiException.badRequest("There are no lessons on a holiday");
        }
        if (changeRepository.existsByTimetable_IdAndLessonDate(slot.getId(), lessonDate)) {
            throw ApiException.conflict("This lesson already has a change; delete it first");
        }

        LessonChange change = copyOf(slot, lessonDate);
        change.setType(request.type());
        change.setReason(request.reason().trim());
        change.setCreatedBy(currentUserProvider.getUserIdOrNull());
        change.setCreatedAt(LocalDateTime.now(clock));
        switch (request.type()) {
            case CANCELLED -> {
                // Nothing moves.
            }
            case RESCHEDULED -> reschedule(change, request);
            case SUBSTITUTED -> substitute(change, request);
        }
        LessonChange saved = changeRepository.saveAndFlush(change);
        if (!saved.getNewDate().isBefore(LocalDate.now(clock))) {
            notifyAffected(saved);
        }
        return toResponse(Lesson.changed(saved));
    }

    @Override
    @Transactional
    public void deleteChange(Long id) {
        changeRepository.acquireLock(JobLocks.SCHEDULE);
        LessonChange change = findChange(id);
        LocalDate today = LocalDate.now(clock);
        if (change.getLessonDate().isBefore(today) || change.getNewDate().isBefore(today)) {
            throw ApiException.conflict("A change to a past lesson is part of the record and cannot be removed");
        }
        Timetable slot = change.getTimetable();
        if (slot != null && slot.getDayOfWeek() == change.getLessonDate().getDayOfWeek()) {
            // The lesson returns to its usual time, which must still be free.
            assertFree(Lesson.regular(slot, change.getLessonDate()), change.getId(), true);
        }
        changeRepository.delete(change);
    }

    @Override
    @Transactional(readOnly = true)
    public List<RosterEntry> getRoster(Long changeId) {
        LessonChange change = findChange(changeId);
        if (currentUserProvider.isTeacher()
                && (change.getTeacher() == null
                        || !change.getTeacher().getId().equals(currentUserProvider.getOwnTeacherId()))) {
            throw new AccessDeniedException("Only the teacher holding this lesson can see its list");
        }
        if (change.getClassRoom() == null || change.getSubject() == null) {
            return List.of();
        }
        LocalDate date = change.getNewDate();
        return enrollmentRepository
                .findByStudent_ClassRoom_IdAndSubject_IdAndStatusOrderByIdAsc(
                        change.getClassRoom().getId(), change.getSubject().getId(), EnrollmentStatus.ACTIVE)
                .stream()
                .filter(enrollment -> enrollment.getTerm() == null
                        || !date.isBefore(enrollment.getTerm().getStartDate())
                                && !date.isAfter(enrollment.getTerm().getEndDate()))
                .map(enrollment -> new RosterEntry(enrollment.getId(), new StudentSummary(
                        enrollment.getStudent().getId(), enrollment.getStudent().getFirstName(),
                        enrollment.getStudent().getLastName())))
                .toList();
    }

    //   ========================= Private Helper Methods ========================

    private LessonChange copyOf(Timetable slot, LocalDate lessonDate) {
        LessonChange change = new LessonChange();
        change.setTimetable(slot);
        change.setLessonDate(lessonDate);
        change.setTitle(slot.getTitle());
        change.setClassRoom(slot.getClassRoom());
        change.setSubject(slot.getSubject());
        change.setOriginalTeacher(slot.getTeacher());
        change.setOriginalStartTime(slot.getStartTime());
        change.setOriginalEndTime(slot.getEndTime());
        change.setNewDate(lessonDate);
        change.setStartTime(slot.getStartTime());
        change.setEndTime(slot.getEndTime());
        change.setRoom(slot.getRoom());
        change.setTeacher(slot.getTeacher());
        return change;
    }

    private void reschedule(LessonChange change, LessonChangeRequest request) {
        if (request.newDate() == null || request.startTime() == null || request.endTime() == null) {
            throw ApiException.badRequest("newDate, startTime and endTime are required to reschedule");
        }
        if (!request.endTime().isAfter(request.startTime())) {
            throw ApiException.badRequest("endTime must be after startTime");
        }
        if (calendar.isHoliday(request.newDate())) {
            throw ApiException.badRequest("A lesson cannot be moved to a holiday");
        }
        String room = request.room() == null || request.room().isBlank() ? change.getRoom() : request.room().trim();
        if (request.newDate().equals(change.getLessonDate()) && request.startTime().equals(change.getStartTime())
                && request.endTime().equals(change.getEndTime()) && Objects.equals(room, change.getRoom())) {
            throw ApiException.badRequest("The new date, time and room are the same as before");
        }
        change.setNewDate(request.newDate());
        change.setStartTime(request.startTime());
        change.setEndTime(request.endTime());
        change.setRoom(room);
        Lesson moved = Lesson.changed(change);
        assertAvailable(moved);
        assertFree(moved, null, true);
        assertNoExam(moved, true);
    }

    private void substitute(LessonChange change, LessonChangeRequest request) {
        Long teacherId = request.substituteTeacherId();
        if (teacherId == null) {
            throw ApiException.badRequest("substituteTeacherId is required");
        }
        if (change.getOriginalTeacher() != null && change.getOriginalTeacher().getId().equals(teacherId)) {
            throw ApiException.badRequest("The substitute must be a different teacher");
        }
        Teacher substitute = teacherRepository.findById(teacherId)
                .orElseThrow(() -> new TeacherNotFoundException(teacherId));
        Subject subject = change.getSubject();
        if (subject != null && substitute.getSubjects().stream().noneMatch(s -> s.getId().equals(subject.getId()))) {
            throw new TeacherNotQualifiedException(teacherId, subject.getId());
        }
        change.setTeacher(substitute);
        // The class and room are already this lesson's; only the new teacher needs to be free.
        Lesson covered = Lesson.changed(change);
        assertAvailable(covered);
        assertFree(covered, null, false);
        assertNoExam(covered, false);
    }

    private void assertFree(Lesson wanted, Long ignoredChangeId, boolean checkPlace) {
        for (Lesson other : calendar.between(wanted.date(), wanted.date())) {
            boolean sameLesson = other.change() == null
                    ? other.timetableId().equals(wanted.timetableId()) && changeDate(wanted).equals(other.date())
                    : other.change().getId().equals(ignoredChangeId);
            if (sameLesson || !other.held()
                    || !other.overlaps(wanted.startTime(), wanted.endTime())) {
                continue;
            }
            if (wanted.teacher() != null && other.teacher() != null
                    && wanted.teacher().getId().equals(other.teacher().getId())) {
                throw ApiException.conflict("The teacher already has a lesson at that time");
            }
            if (checkPlace && wanted.classRoom() != null && other.classRoom() != null
                    && wanted.classRoom().getId().equals(other.classRoom().getId())) {
                throw ApiException.conflict("The class already has a lesson at that time");
            }
            if (checkPlace && wanted.room() != null && other.room() != null
                    && wanted.room().trim().equalsIgnoreCase(other.room().trim())) {
                throw ApiException.conflict("The room is already in use at that time");
            }
        }
    }

    private void assertAvailable(Lesson wanted) {
        if (wanted.teacher() != null) {
            teacherAvailability.assertNotOnLeave(wanted.teacher().getId(), wanted.date());
        }
    }

    private void assertNoExam(Lesson wanted, boolean checkPlace) {
        for (ExamSession exam : examSessionRepository.findByExamDateBetween(wanted.date(), wanted.date())) {
            if (!exam.overlaps(wanted.startTime(), wanted.endTime())) {
                continue;
            }
            if (wanted.classRoom() != null && exam.getClassRoom().getId().equals(wanted.classRoom().getId())) {
                throw ApiException.conflict("The class has an exam at that time");
            }
            if (wanted.teacher() != null && exam.getInvigilator() != null
                    && exam.getInvigilator().getId().equals(wanted.teacher().getId())) {
                throw ApiException.conflict("The teacher invigilates an exam at that time");
            }
            if (checkPlace && exam.getRoom().hasName(wanted.room())) {
                throw ApiException.conflict("The room holds an exam at that time");
            }
        }
    }

    // The date the lesson normally takes place, which differs from its actual date when moved.
    private LocalDate changeDate(Lesson lesson) {
        return lesson.change() != null ? lesson.change().getLessonDate() : lesson.date();
    }

    private Predicate<Lesson> visibleToCaller() {
        if (currentUserProvider.isTeacher()) {
            Long teacherId = currentUserProvider.getOwnTeacherId();
            return lesson -> teaches(lesson, teacherId);
        }
        if (currentUserProvider.isStudent()) {
            return inClassRoomsOf(Set.of(currentUserProvider.getOwnStudentId()));
        }
        if (currentUserProvider.isParent()) {
            return inClassRoomsOf(currentUserProvider.getOwnStudentIds());
        }
        return lesson -> true;
    }

    private Predicate<Lesson> inClassRoomsOf(Set<Long> studentIds) {
        Set<Long> classRoomIds = studentRepository.findAllById(studentIds).stream()
                .map(Student::getClassRoom)
                .filter(Objects::nonNull)
                .map(ClassRoom::getId)
                .collect(Collectors.toSet());
        return lesson -> lesson.classRoom() != null && classRoomIds.contains(lesson.classRoom().getId());
    }

    // Includes a teacher who was replaced, so they can see that the lesson is covered.
    private boolean teaches(Lesson lesson, Long teacherId) {
        return lesson.teacher() != null && teacherId.equals(lesson.teacher().getId())
                || lesson.change() != null && lesson.change().getOriginalTeacher() != null
                        && teacherId.equals(lesson.change().getOriginalTeacher().getId());
    }

    private void notifyAffected(LessonChange change) {
        Set<Long> userIds = new LinkedHashSet<>();
        Stream.of(change.getOriginalTeacher(), change.getTeacher())
                .filter(teacher -> teacher != null && teacher.getUser() != null)
                .forEach(teacher -> userIds.add(teacher.getUser().getId()));
        if (change.getClassRoom() != null) {
            studentRepository.findByClassRoom_Id(change.getClassRoom().getId()).stream()
                    .filter(student -> student.getUser() != null)
                    .forEach(student -> userIds.add(student.getUser().getId()));
        }
        String lesson = change.getTitle() + " on " + change.getLessonDate();
        String message = switch (change.getType()) {
            case CANCELLED -> lesson + " is cancelled";
            case RESCHEDULED -> lesson + " moved to " + change.getNewDate() + " at " + change.getStartTime();
            case SUBSTITUTED -> lesson + " will be taught by " + change.getTeacher().getFirstName() + " "
                    + change.getTeacher().getLastName();
        };
        userIds.forEach(userId -> notificationService.notify(userId, NotificationType.LESSON_CHANGED, message));
    }

    private LessonChange findChange(Long id) {
        return changeRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("Lesson change " + id + " was not found"));
    }

    private LessonResponse toResponse(Lesson lesson) {
        ClassRoom classRoom = lesson.classRoom();
        Subject subject = lesson.subject();
        LessonChange change = lesson.change();
        return new LessonResponse(
                lesson.date(), lesson.startTime(), lesson.endTime(), lesson.title(), lesson.room(),
                classRoom != null ? new ClassRoomSummary(classRoom.getId(), classRoom.getName()) : null,
                subject != null ? new SubjectSummary(subject.getId(), subject.getName()) : null,
                summaryOf(lesson.teacher()),
                lesson.status(),
                lesson.timetableId(),
                change != null ? change.getId() : null,
                change != null ? change.getLessonDate() : null,
                change != null ? summaryOf(change.getOriginalTeacher()) : null,
                change != null ? change.getReason() : null);
    }

    private TeacherSummary summaryOf(Teacher teacher) {
        return teacher != null
                ? new TeacherSummary(teacher.getId(), teacher.getFirstName(), teacher.getLastName())
                : null;
    }
}
