package school_management_system.com.school_management_system.absence;

import school_management_system.com.school_management_system.notification.NotificationText;
import school_management_system.com.school_management_system.common.exception.ApiException;
import school_management_system.com.school_management_system.attendance.AttendanceJournal;
import school_management_system.com.school_management_system.attendance.AttendanceAction;
import school_management_system.com.school_management_system.academicyear.AcademicYearGuard;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import school_management_system.com.school_management_system.attendance.Attendance;
import school_management_system.com.school_management_system.attendance.AttendanceRepository;
import school_management_system.com.school_management_system.attendance.AttendanceStatus;
import school_management_system.com.school_management_system.common.response.PageResponse;
import school_management_system.com.school_management_system.common.response.Paging;
import school_management_system.com.school_management_system.common.security.CurrentUserProvider;
import school_management_system.com.school_management_system.enrollment.StudentSummary;
import school_management_system.com.school_management_system.guardian.Guardian;
import school_management_system.com.school_management_system.guardian.GuardianNotFoundException;
import school_management_system.com.school_management_system.guardian.GuardianRepository;
import school_management_system.com.school_management_system.guardian.GuardianSummary;
import school_management_system.com.school_management_system.notification.NotificationService;
import school_management_system.com.school_management_system.notification.NotificationType;
import school_management_system.com.school_management_system.student.Student;
import school_management_system.com.school_management_system.student.StudentNotFoundException;
import school_management_system.com.school_management_system.student.StudentRepository;
import school_management_system.com.school_management_system.teacher.Teacher;
import school_management_system.com.school_management_system.user.User;

@Service
public class AbsenceExcuseServiceImpl implements AbsenceExcuseService {

    private static final Sort NEWEST_FIRST = Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"));

    private final AbsenceExcuseRepository absenceExcuseRepository;
    private final AttendanceRepository attendanceRepository;
    private final StudentRepository studentRepository;
    private final GuardianRepository guardianRepository;
    private final CurrentUserProvider currentUserProvider;
    private final NotificationService notificationService;
    private final AcademicYearGuard academicYearGuard;
    private final AttendanceJournal attendanceJournal;

    public AbsenceExcuseServiceImpl(
            AbsenceExcuseRepository absenceExcuseRepository,
            AttendanceRepository attendanceRepository,
            StudentRepository studentRepository,
            GuardianRepository guardianRepository,
            CurrentUserProvider currentUserProvider,
            NotificationService notificationService,
            AcademicYearGuard academicYearGuard,
            AttendanceJournal attendanceJournal) {
        this.absenceExcuseRepository = absenceExcuseRepository;
        this.attendanceRepository = attendanceRepository;
        this.studentRepository = studentRepository;
        this.guardianRepository = guardianRepository;
        this.currentUserProvider = currentUserProvider;
        this.notificationService = notificationService;
        this.academicYearGuard = academicYearGuard;
        this.attendanceJournal = attendanceJournal;
    }

    @Override
    @Transactional
    public AbsenceExcuseResponse create(AbsenceExcuseRequest request) {
        validateDateRange(request);
        if (!currentUserProvider.getOwnStudentIds().contains(request.getStudentId())) {
            throw new AccessDeniedException("You can only excuse absences for your own children");
        }

        AbsenceExcuse absenceExcuse = new AbsenceExcuse();
        absenceExcuse.setStudent(findStudent(request.getStudentId()));
        absenceExcuse.setGuardian(findGuardian(currentUserProvider.getOwnGuardianId()));
        absenceExcuse.setStartDate(request.getStartDate());
        absenceExcuse.setEndDate(request.getEndDate());
        absenceExcuse.setReason(request.getReason());
        absenceExcuse.setStatus(AbsenceExcuseStatus.PENDING);
        absenceExcuse.setCreatedAt(LocalDateTime.now());

        AbsenceExcuse saved = absenceExcuseRepository.save(absenceExcuse);
        notifyHomeroomTeacher(saved);
        return toResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<AbsenceExcuseResponse> getMine(int page, int size) {
        Pageable pageable = Paging.of(page, size, NEWEST_FIRST);
        // A parent who is no longer linked to a child no longer sees that child's excuses.
        Page<AbsenceExcuse> absenceExcusePage = absenceExcuseRepository.findByGuardian_IdAndStudent_IdIn(
                currentUserProvider.getOwnGuardianId(), currentUserProvider.getOwnStudentIds(), pageable);
        return PageResponse.from(absenceExcusePage.map(this::toResponse));
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<AbsenceExcuseResponse> getAll(AbsenceExcuseStatus status, int page, int size) {
        Pageable pageable = Paging.of(page, size, NEWEST_FIRST);
        Page<AbsenceExcuse> absenceExcusePage;
        if (currentUserProvider.isTeacher()) {
            Long teacherId = currentUserProvider.getOwnTeacherId();
            absenceExcusePage = status != null
                    ? absenceExcuseRepository.findByStudent_ClassRoom_HomeroomTeacher_IdAndStatus(teacherId, status, pageable)
                    : absenceExcuseRepository.findByStudent_ClassRoom_HomeroomTeacher_Id(teacherId, pageable);
        } else {
            absenceExcusePage = status != null
                    ? absenceExcuseRepository.findByStatus(status, pageable)
                    : absenceExcuseRepository.findAll(pageable);
        }
        return PageResponse.from(absenceExcusePage.map(this::toResponse));
    }

    // @Transactional: approving writes to two tables (the excuse and the
    // student's attendance rows). If anything fails halfway, both roll back
    // together - there's never an APPROVED excuse whose absences are still ABSENT.
    @Override
    @Transactional
    public AbsenceExcuseResponse approve(Long id, AbsenceExcuseDecisionRequest request) {
        AbsenceExcuse absenceExcuse = findPendingExcuseICanDecide(id);

        List<Attendance> absences = attendanceRepository.findByEnrollment_Student_IdAndAttendanceDateBetweenAndStatus(
                absenceExcuse.getStudent().getId(),
                absenceExcuse.getStartDate(),
                absenceExcuse.getEndDate(),
                AttendanceStatus.ABSENT);
        absences.forEach(attendance -> academicYearGuard.assertOpen(attendance.getEnrollment().getTerm()));
        absences.forEach(attendance -> {
            attendance.setStatus(AttendanceStatus.EXCUSED);
            attendanceJournal.changed(attendance, AttendanceAction.EXCUSED,
                    attendance.getAttendanceDate(), AttendanceStatus.ABSENT, absenceExcuse.getReason());
        });
        attendanceRepository.saveAll(absences);

        absenceExcuse.setExcusedAttendanceCount(absences.size());
        return decide(absenceExcuse, AbsenceExcuseStatus.APPROVED, request, NotificationType.ABSENCE_EXCUSE_APPROVED);
    }

    @Override
    @Transactional
    public AbsenceExcuseResponse reject(Long id, AbsenceExcuseDecisionRequest request) {
        AbsenceExcuse absenceExcuse = findPendingExcuseICanDecide(id);
        if (request.getNote() == null || request.getNote().isBlank()) {
            throw ApiException.badRequest("A note explaining the rejection is required");
        }
        return decide(absenceExcuse, AbsenceExcuseStatus.REJECTED, request, NotificationType.ABSENCE_EXCUSE_REJECTED);
    }

    //   ========================= Private Helper Methods ========================

    private void validateDateRange(AbsenceExcuseRequest request) {
        if (request.getEndDate().isBefore(request.getStartDate())) {
            throw new InvalidAbsenceExcuseDateRangeException("endDate cannot be before startDate");
        }
        if (request.getEndDate().isAfter(LocalDate.now())) {
            throw new InvalidAbsenceExcuseDateRangeException(
                    "An excuse is for absences that already happened - use a leave request for future dates");
        }
    }

    private AbsenceExcuse findPendingExcuseICanDecide(Long id) {
        AbsenceExcuse absenceExcuse = absenceExcuseRepository.findById(id)
                .orElseThrow(() -> new AbsenceExcuseNotFoundException(id));
        assertCanDecide(absenceExcuse);
        if (absenceExcuse.getStatus() != AbsenceExcuseStatus.PENDING) {
            throw new AbsenceExcuseAlreadyDecidedException(absenceExcuse.getId(), absenceExcuse.getStatus());
        }
        return absenceExcuse;
    }

    private AbsenceExcuseResponse decide(
            AbsenceExcuse absenceExcuse,
            AbsenceExcuseStatus decision,
            AbsenceExcuseDecisionRequest request,
            NotificationType notificationType) {
        absenceExcuse.setStatus(decision);
        absenceExcuse.setReviewNote(request.getNote());
        absenceExcuse.setReviewerUserId(currentUserProvider.getPrincipal().getId());
        absenceExcuse.setDecidedAt(LocalDateTime.now());

        AbsenceExcuse saved = absenceExcuseRepository.save(absenceExcuse);
        notifyGuardian(saved, notificationType);
        return toResponse(saved);
    }

    private void assertCanDecide(AbsenceExcuse absenceExcuse) {
        if (!currentUserProvider.isTeacher()) {
            return;
        }
        Teacher homeroomTeacher = homeroomTeacherOf(absenceExcuse.getStudent());
        if (homeroomTeacher == null || !homeroomTeacher.getId().equals(currentUserProvider.getOwnTeacherId())) {
            throw new AccessDeniedException(
                    "Teachers can only approve or reject excuses for students in their own class");
        }
    }

    private void notifyHomeroomTeacher(AbsenceExcuse absenceExcuse) {
        Teacher homeroomTeacher = homeroomTeacherOf(absenceExcuse.getStudent());
        if (homeroomTeacher == null || homeroomTeacher.getUser() == null) {
            return;
        }
        Student student = absenceExcuse.getStudent();
        String message = "New absence excuse for " + student.getFirstName() + " " + student.getLastName()
                + " (" + absenceExcuse.getStartDate() + " to " + absenceExcuse.getEndDate() + ") is waiting for review.";
        notificationService.notify(
                homeroomTeacher.getUser().getId(), NotificationType.ABSENCE_EXCUSE_SUBMITTED, message);
    }

    private void notifyGuardian(AbsenceExcuse absenceExcuse, NotificationType notificationType) {
        User user = absenceExcuse.getGuardian().getUser();
        if (user == null) {
            return;
        }
        String decision = notificationType == NotificationType.ABSENCE_EXCUSE_APPROVED ? "approved" : "rejected";
        String message = "Your absence excuse for " + absenceExcuse.getStudent().getFirstName()
                + " (" + absenceExcuse.getStartDate() + " to " + absenceExcuse.getEndDate()
                + ") has been " + decision + "."
                + NotificationText.reason(absenceExcuse.getStatus() == AbsenceExcuseStatus.REJECTED
                        ? absenceExcuse.getReviewNote() : null, 300);
        notificationService.notify(user.getId(), notificationType, message);
    }

    private Teacher homeroomTeacherOf(Student student) {
        return student.getClassRoom() != null ? student.getClassRoom().getHomeroomTeacher() : null;
    }

    private Student findStudent(Long id) {
        return studentRepository.findById(id)
                .orElseThrow(() -> new StudentNotFoundException(id));
    }

    private Guardian findGuardian(Long id) {
        return guardianRepository.findById(id)
                .orElseThrow(() -> new GuardianNotFoundException(id));
    }

    private AbsenceExcuseResponse toResponse(AbsenceExcuse absenceExcuse) {
        AbsenceExcuseResponse response = new AbsenceExcuseResponse();
        response.setId(absenceExcuse.getId());

        Student student = absenceExcuse.getStudent();
        response.setStudent(new StudentSummary(student.getId(), student.getFirstName(), student.getLastName()));

        Guardian guardian = absenceExcuse.getGuardian();
        response.setGuardian(new GuardianSummary(guardian.getId(), guardian.getFirstName(), guardian.getLastName()));

        response.setStartDate(absenceExcuse.getStartDate());
        response.setEndDate(absenceExcuse.getEndDate());
        response.setReason(absenceExcuse.getReason());
        response.setStatus(absenceExcuse.getStatus());
        response.setReviewNote(absenceExcuse.getReviewNote());
        response.setExcusedAttendanceCount(absenceExcuse.getExcusedAttendanceCount());
        response.setCreatedAt(absenceExcuse.getCreatedAt());
        response.setDecidedAt(absenceExcuse.getDecidedAt());
        return response;
    }
}
