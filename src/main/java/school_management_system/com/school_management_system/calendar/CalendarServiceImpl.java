package school_management_system.com.school_management_system.calendar;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import school_management_system.com.school_management_system.assignment.Assignment;
import school_management_system.com.school_management_system.assignment.AssignmentAccess;
import school_management_system.com.school_management_system.assignment.AssignmentRepository;
import school_management_system.com.school_management_system.assignment.AssignmentStatus;
import school_management_system.com.school_management_system.common.exception.ApiException;
import school_management_system.com.school_management_system.common.security.CurrentUserProvider;
import school_management_system.com.school_management_system.examperiod.ExamPeriodRepository;
import school_management_system.com.school_management_system.examsession.ExamSessionService;
import school_management_system.com.school_management_system.holiday.HolidayRepository;
import school_management_system.com.school_management_system.invoice.Invoice;
import school_management_system.com.school_management_system.invoice.InvoiceRepository;
import school_management_system.com.school_management_system.invoice.InvoiceStatus;
import school_management_system.com.school_management_system.schedule.LessonStatus;
import school_management_system.com.school_management_system.schedule.ScheduleService;

@Service
public class CalendarServiceImpl implements CalendarService {

    private static final int MAX_DAYS = 31;
    private static final List<InvoiceStatus> OPEN = List.of(
            InvoiceStatus.UNPAID, InvoiceStatus.PARTIALLY_PAID, InvoiceStatus.OVERDUE);

    private final HolidayRepository holidayRepository;
    private final ExamPeriodRepository examPeriodRepository;
    private final ExamSessionService examSessionService;
    private final ScheduleService scheduleService;
    private final AssignmentRepository assignmentRepository;
    private final AssignmentAccess assignmentAccess;
    private final InvoiceRepository invoiceRepository;
    private final CurrentUserProvider currentUserProvider;

    public CalendarServiceImpl(
            HolidayRepository holidayRepository,
            ExamPeriodRepository examPeriodRepository,
            ExamSessionService examSessionService,
            ScheduleService scheduleService,
            AssignmentRepository assignmentRepository,
            AssignmentAccess assignmentAccess,
            InvoiceRepository invoiceRepository,
            CurrentUserProvider currentUserProvider) {
        this.holidayRepository = holidayRepository;
        this.examPeriodRepository = examPeriodRepository;
        this.examSessionService = examSessionService;
        this.scheduleService = scheduleService;
        this.assignmentRepository = assignmentRepository;
        this.assignmentAccess = assignmentAccess;
        this.invoiceRepository = invoiceRepository;
        this.currentUserProvider = currentUserProvider;
    }

    @Override
    @Transactional(readOnly = true)
    public List<CalendarEvent> getEvents(LocalDate from, LocalDate to, Set<CalendarEventType> types) {
        if (to.isBefore(from) || from.plusDays(MAX_DAYS - 1L).isBefore(to)) {
            throw ApiException.badRequest("Choose a range of 1 to " + MAX_DAYS + " days");
        }
        // Lessons are many, so they come only when asked for.
        Set<CalendarEventType> wanted = types == null || types.isEmpty()
                ? EnumSet.complementOf(EnumSet.of(CalendarEventType.LESSON))
                : EnumSet.copyOf(types);
        List<CalendarEvent> events = new ArrayList<>();
        if (wanted.contains(CalendarEventType.HOLIDAY)) {
            holidayRepository.findByStartDateLessThanEqualAndEndDateGreaterThanEqual(to, from)
                    .forEach(holiday -> events.add(CalendarEvent.allDay(CalendarEventType.HOLIDAY,
                            holiday.getStartDate(), holiday.getEndDate(), holiday.getName(), holiday.getId())));
        }
        if (wanted.contains(CalendarEventType.EXAM_PERIOD)) {
            examPeriodRepository.findByStartDateLessThanEqualAndEndDateGreaterThanEqual(to, from)
                    .forEach(period -> events.add(CalendarEvent.allDay(CalendarEventType.EXAM_PERIOD,
                            period.getStartDate(), period.getEndDate(), period.getName(), period.getId())));
        }
        if (wanted.contains(CalendarEventType.EXAM)) {
            // The exam service already limits families to their own classrooms.
            examSessionService.getAll(null).stream()
                    .filter(exam -> within(exam.examDate(), from, to))
                    .forEach(exam -> events.add(new CalendarEvent(CalendarEventType.EXAM, exam.examDate(),
                            exam.examDate(), exam.startTime(), exam.endTime(),
                            exam.subject().getName() + " exam, " + exam.classRoom().getName(), exam.id(), null)));
        }
        if (wanted.contains(CalendarEventType.LESSON)) {
            scheduleService.getSchedule(from, to, null, null).stream()
                    .filter(lesson -> lesson.status() != LessonStatus.CANCELLED
                            && lesson.status() != LessonStatus.REPLACED_BY_EXAM)
                    .forEach(lesson -> events.add(new CalendarEvent(CalendarEventType.LESSON, lesson.date(),
                            lesson.date(), lesson.startTime(), lesson.endTime(), lesson.title(),
                            lesson.timetableId(), null)));
        }
        if (wanted.contains(CalendarEventType.ASSIGNMENT_DUE)) {
            assignmentsDue(from, to).forEach(assignment -> events.add(CalendarEvent.allDay(
                    CalendarEventType.ASSIGNMENT_DUE, assignment.getDueDate(), assignment.getDueDate(),
                    assignment.getTitle(), assignment.getId())));
        }
        if (wanted.contains(CalendarEventType.PAYMENT_DUE)) {
            paymentsDue(from, to).forEach(invoice -> events.add(new CalendarEvent(
                    CalendarEventType.PAYMENT_DUE, invoice.getDueDate(), invoice.getDueDate(), null, null,
                    invoice.getDescription(), invoice.getId(), invoice.getStudent().getId())));
        }
        events.sort(Comparator.comparing(CalendarEvent::date)
                .thenComparing(CalendarEvent::startTime, Comparator.nullsFirst(Comparator.naturalOrder()))
                .thenComparing(CalendarEvent::type)
                .thenComparing(CalendarEvent::referenceId, Comparator.nullsLast(Comparator.naturalOrder())));
        return events;
    }

    /** Teachers see their own; administrators all; families those of enrolled subjects. */
    private List<Assignment> assignmentsDue(LocalDate from, LocalDate to) {
        List<Assignment> published = assignmentRepository
                .findByStatusAndDueDateBetween(AssignmentStatus.PUBLISHED, from, to);
        if (currentUserProvider.isTeacher()) {
            Long teacherId = currentUserProvider.getOwnTeacherId();
            return published.stream().filter(a -> a.getTeacher().getId().equals(teacherId)).toList();
        }
        if (currentUserProvider.isStudent() || currentUserProvider.isParent()) {
            Set<Long> subjects = currentUserProvider.isStudent()
                    ? assignmentAccess.enrolledSubjectIds(currentUserProvider.getOwnStudentId())
                    : assignmentAccess.childrenSubjectIds();
            return published.stream().filter(a -> subjects.contains(a.getSubject().getId())).toList();
        }
        return published;
    }

    /** Only families: the school-wide list is in the financial reports. */
    private List<Invoice> paymentsDue(LocalDate from, LocalDate to) {
        Set<Long> studentIds;
        if (currentUserProvider.isStudent()) {
            studentIds = Set.of(currentUserProvider.getOwnStudentId());
        } else if (currentUserProvider.isParent()) {
            studentIds = currentUserProvider.getOwnStudentIds();
        } else {
            return List.of();
        }
        return studentIds.isEmpty() ? List.of()
                : invoiceRepository.findByStudent_IdInAndStatusInAndDueDateBetween(studentIds, OPEN, from, to);
    }

    private static boolean within(LocalDate date, LocalDate from, LocalDate to) {
        return !date.isBefore(from) && !date.isAfter(to);
    }
}
