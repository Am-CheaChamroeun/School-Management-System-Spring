package school_management_system.com.school_management_system.dashboard;

import school_management_system.com.school_management_system.schedule.ScheduleService;
import school_management_system.com.school_management_system.schedule.LessonStatus;
import school_management_system.com.school_management_system.schedule.LessonResponse;
import school_management_system.com.school_management_system.gradeappeal.GradeAppealStatus;
import school_management_system.com.school_management_system.gradeappeal.GradeAppealRepository;
import school_management_system.com.school_management_system.grade.GradeRepository;
import org.springframework.data.domain.PageRequest;
import java.util.List;
import java.time.LocalTime;
import java.time.LocalDateTime;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import school_management_system.com.school_management_system.calendar.CalendarService;
import school_management_system.com.school_management_system.common.security.CurrentUserProvider;
import school_management_system.com.school_management_system.user.UserPrincipal;

@Service
public class OverviewServiceImpl implements OverviewService {

    private static final int ALERT_DAYS = 7;

    private final OverviewCounts counts;
    private final StudentOverviews studentOverviews;
    private final CalendarService calendarService;
    private final ScheduleService scheduleService;
    private final GradeRepository gradeRepository;
    private final GradeAppealRepository appealRepository;
    private final CurrentUserProvider currentUserProvider;
    private final Clock clock;

    public OverviewServiceImpl(OverviewCounts counts, StudentOverviews studentOverviews,
            CalendarService calendarService, ScheduleService scheduleService, GradeRepository gradeRepository,
            GradeAppealRepository appealRepository, CurrentUserProvider currentUserProvider, Clock clock) {
        this.counts = counts;
        this.studentOverviews = studentOverviews;
        this.calendarService = calendarService;
        this.scheduleService = scheduleService;
        this.gradeRepository = gradeRepository;
        this.appealRepository = appealRepository;
        this.currentUserProvider = currentUserProvider;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public OverviewResponse getOwn() {
        UserPrincipal principal = currentUserProvider.getPrincipal();
        LocalDate today = LocalDate.now(clock);
        Map<String, Long> waiting;
        BigDecimal outstanding = null;
        List<LessonResponse> lessons = List.of();
        List<StudentOverview> students = List.of();
        switch (principal.getRole()) {
            case ADMIN -> {
                waiting = counts.forAdministrator(LocalDateTime.now(clock).minusDays(ALERT_DAYS));
                outstanding = counts.outstanding(null);
            }
            case TEACHER -> {
                Long teacherId = currentUserProvider.getOwnTeacherId();
                lessons = scheduleService.getSchedule(today, today, null, teacherId);
                waiting = counts.forTeacher(teacherId);
                addTeacherWork(waiting, teacherId, lessons, today);
            }
            default -> {
                Set<Long> studentIds = currentUserProvider.isStudent()
                        ? Set.of(currentUserProvider.getOwnStudentId())
                        : currentUserProvider.getOwnStudentIds();
                lessons = scheduleService.getSchedule(today, today, null, null);
                waiting = counts.forStudents(studentIds, today);
                outstanding = counts.outstanding(studentIds);
                students = studentOverviews.of(studentIds, today);
            }
        }
        return new OverviewResponse(principal.getRole(), counts.unread(principal.getId()), waiting, outstanding,
                lessons, students, calendarService.getEvents(today, today.plusDays(6), Set.of()));
    }

    private void addTeacherWork(Map<String, Long> waiting, Long teacherId, List<LessonResponse> lessons,
            LocalDate today) {
        boolean subjectWide = currentUserProvider.isSubjectWideTeacherScope();
        waiting.put("gradesToSubmit", gradeRepository.countDraftsRecordableBy(teacherId, subjectWide, today));
        waiting.put("gradeAppeals", appealRepository.findDecidableByTeacher(teacherId, subjectWide, today,
                Set.of(GradeAppealStatus.PENDING), PageRequest.of(0, 1)).getTotalElements());
        // Only lessons that have started: there is nothing to take before then.
        LocalTime now = LocalTime.now(clock);
        waiting.put("lessonsWithoutAttendance", lessons.stream()
                .filter(lesson -> lesson.status() != LessonStatus.CANCELLED
                        && lesson.status() != LessonStatus.REPLACED_BY_EXAM)
                // A lesson moved to another day is listed on this one only if this is its new date.
                .filter(lesson -> today.equals(lesson.date()) && !lesson.startTime().isAfter(now))
                .filter(lesson -> lesson.teacher() != null && teacherId.equals(lesson.teacher().getId()))
                .filter(lesson -> lesson.classRoom() != null && lesson.subject() != null
                        && counts.attendanceMissing(lesson.classRoom().getId(), lesson.subject().getId(), today))
                .count());
    }
}
