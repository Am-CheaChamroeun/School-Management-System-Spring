package school_management_system.com.school_management_system.attendancecorrection;

import java.time.LocalDate;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import school_management_system.com.school_management_system.academicyear.AcademicYearGuard;
import school_management_system.com.school_management_system.attendance.Attendance;
import school_management_system.com.school_management_system.attendance.AttendanceAction;
import school_management_system.com.school_management_system.attendance.AttendanceDeletedEvent;
import school_management_system.com.school_management_system.attendance.AttendanceJournal;
import school_management_system.com.school_management_system.attendance.AttendanceMarkedEvent;
import school_management_system.com.school_management_system.attendance.AttendanceNotFoundException;
import school_management_system.com.school_management_system.attendance.AttendanceRepository;
import school_management_system.com.school_management_system.attendance.AttendanceStatus;
import school_management_system.com.school_management_system.common.exception.ApiException;
import school_management_system.com.school_management_system.common.response.PageResponse;
import school_management_system.com.school_management_system.common.response.Paging;
import school_management_system.com.school_management_system.common.security.CurrentUserProvider;
import school_management_system.com.school_management_system.common.security.StudentAccessPolicy;
import school_management_system.com.school_management_system.common.security.TeacherRecordPolicy;
import school_management_system.com.school_management_system.enrollment.Enrollment;
import school_management_system.com.school_management_system.notification.NotificationService;
import school_management_system.com.school_management_system.notification.NotificationType;
import school_management_system.com.school_management_system.user.Role;

@Service
public class AttendanceCorrectionServiceImpl implements AttendanceCorrectionService {

    private static final Sort NEWEST_FIRST = Sort.by(Sort.Order.desc("id"));

    private final AttendanceCorrectionRepository correctionRepository;
    private final AttendanceRepository attendanceRepository;
    private final AttendanceJournal journal;
    private final NotificationService notificationService;
    private final AcademicYearGuard academicYearGuard;
    private final ApplicationEventPublisher eventPublisher;
    private final CurrentUserProvider currentUserProvider;
    private final Clock clock;

    public AttendanceCorrectionServiceImpl(
            AttendanceCorrectionRepository correctionRepository,
            AttendanceRepository attendanceRepository,
            AttendanceJournal journal,
            NotificationService notificationService,
            AcademicYearGuard academicYearGuard,
            ApplicationEventPublisher eventPublisher,
            CurrentUserProvider currentUserProvider,
            Clock clock) {
        this.correctionRepository = correctionRepository;
        this.attendanceRepository = attendanceRepository;
        this.journal = journal;
        this.notificationService = notificationService;
        this.academicYearGuard = academicYearGuard;
        this.eventPublisher = eventPublisher;
        this.currentUserProvider = currentUserProvider;
        this.clock = clock;
    }

    @Override
    @Transactional
    public CorrectionResponse request(CorrectionRequest request) {
        Attendance attendance = attendanceRepository.findByIdForUpdate(request.attendanceId())
                .orElseThrow(() -> new AttendanceNotFoundException(request.attendanceId()));
        assertCanAskAbout(attendance.getEnrollment());
        academicYearGuard.assertOpen(attendance.getEnrollment().getTerm());
        if (request.requestedStatus() == AttendanceStatus.EXCUSED) {
            throw ApiException.badRequest("An absence is excused through an absence excuse");
        }
        if (request.requestedStatus() == attendance.getStatus()) {
            throw ApiException.badRequest("The record already says " + attendance.getStatus());
        }
        if (correctionRepository.existsByAttendanceIdAndStatus(attendance.getId(), CorrectionStatus.PENDING)) {
            throw ApiException.conflict("A correction for this record is already waiting");
        }

        AttendanceCorrection correction = new AttendanceCorrection();
        correction.setAttendanceId(attendance.getId());
        correction.setEnrollment(attendance.getEnrollment());
        correction.setAttendanceDate(attendance.getAttendanceDate());
        correction.setStatusAtRequest(attendance.getStatus());
        correction.setRequestedStatus(request.requestedStatus());
        correction.setReason(request.reason().trim());
        correction.setStatus(CorrectionStatus.PENDING);
        correction.setRequestedBy(currentUserProvider.getPrincipal().getId());
        correction.setRequestedByRole(currentUserProvider.getPrincipal().getRole());
        correction.setCreatedAt(LocalDateTime.now(clock));
        return CorrectionResponse.from(correctionRepository.save(correction));
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<CorrectionResponse> getAll(CorrectionStatus status, int page, int size) {
        Pageable pageable = Paging.of(page, size, NEWEST_FIRST);
        Set<CorrectionStatus> statuses = status != null ? Set.of(status) : EnumSet.allOf(CorrectionStatus.class);
        Page<AttendanceCorrection> corrections;
        if (currentUserProvider.isStudent()) {
            corrections = correctionRepository.findByEnrollment_Student_IdInAndStatusIn(
                    Set.of(currentUserProvider.getOwnStudentId()), statuses, pageable);
        } else if (currentUserProvider.isParent()) {
            corrections = correctionRepository.findByEnrollment_Student_IdInAndStatusIn(
                    currentUserProvider.getOwnStudentIds(), statuses, pageable);
        } else if (currentUserProvider.isTeacher()) {
            corrections = correctionRepository.findVisibleToTeacher(currentUserProvider.getOwnTeacherId(),
                    currentUserProvider.getPrincipal().getId(), currentUserProvider.isSubjectWideTeacherScope(),
                    LocalDate.now(clock), statuses, pageable);
        } else {
            corrections = correctionRepository.findByStatusIn(statuses, pageable);
        }
        return PageResponse.from(corrections.map(CorrectionResponse::from));
    }

    @Override
    @Transactional(readOnly = true)
    public CorrectionResponse getById(Long id) {
        AttendanceCorrection correction = correctionRepository.findById(id).orElseThrow(() -> notFound(id));
        if (!isOwnRequest(correction)) {
            assertCanSee(correction.getEnrollment());
        }
        return CorrectionResponse.from(correction);
    }

    @Override
    @Transactional
    public CorrectionResponse approve(Long id, CorrectionDecisionRequest request) {
        AttendanceCorrection correction = lockPendingDecidable(id);
        Attendance attendance = attendanceRepository.findByIdForUpdate(correction.getAttendanceId())
                .orElseThrow(() -> ApiException.conflict("The attendance record no longer exists"));
        academicYearGuard.assertOpen(attendance.getEnrollment().getTerm());
        if (attendance.getStatus() != correction.getStatusAtRequest()
                || !attendance.getAttendanceDate().equals(correction.getAttendanceDate())) {
            throw ApiException.conflict("The record changed after this request was made; reject it and ask again");
        }
        attendance.setStatus(correction.getRequestedStatus());
        journal.changed(attendance, AttendanceAction.CORRECTED, correction.getAttendanceDate(),
                correction.getStatusAtRequest(), correction.getReason());
        if (attendance.getStatus() == AttendanceStatus.ABSENT || attendance.getStatus() == AttendanceStatus.LATE) {
            eventPublisher.publishEvent(new AttendanceMarkedEvent(List.of(attendance)));
        }
        return decide(correction, CorrectionStatus.APPROVED, request.note());
    }

    @Override
    @Transactional
    public CorrectionResponse reject(Long id, CorrectionDecisionRequest request) {
        return decide(lockPendingDecidable(id), CorrectionStatus.REJECTED, request.note());
    }

    @Override
    @Transactional
    public CorrectionResponse cancel(Long id) {
        AttendanceCorrection correction = correctionRepository.findByIdForUpdate(id).orElseThrow(() -> notFound(id));
        if (!isOwnRequest(correction)) {
            throw new AccessDeniedException("Only the person who asked can cancel a request");
        }
        assertPending(correction);
        correction.setStatus(CorrectionStatus.CANCELLED);
        correction.setDecidedAt(LocalDateTime.now(clock));
        return CorrectionResponse.from(correction);
    }

    /** A deleted record cannot be corrected any more; the request is kept. */
    @EventListener
    @Transactional
    public void onAttendanceDeleted(AttendanceDeletedEvent event) {
        correctionRepository.findByAttendanceIdAndStatus(event.attendanceId(), CorrectionStatus.PENDING)
                .forEach(correction -> {
                    correction.setStatus(CorrectionStatus.CANCELLED);
                    correction.setReviewNote("The attendance record was deleted");
                    correction.setDecidedAt(LocalDateTime.now(clock));
                });
    }

    //   ========================= Private Helper Methods ========================

    private AttendanceCorrection lockPendingDecidable(Long id) {
        AttendanceCorrection correction = correctionRepository.findByIdForUpdate(id).orElseThrow(() -> notFound(id));
        if (currentUserProvider.isTeacher()) {
            TeacherRecordPolicy.assertCanRecord(
                    currentUserProvider, correction.getEnrollment(), "decide corrections");
            // Teachers do not check each other's, or their own, changes.
            if (correction.getRequestedByRole() == Role.TEACHER) {
                throw new AccessDeniedException("An administrator decides requests made by teachers");
            }
        }
        assertPending(correction);
        return correction;
    }

    private void assertPending(AttendanceCorrection correction) {
        if (correction.getStatus() != CorrectionStatus.PENDING) {
            throw ApiException.conflict("This request is already " + correction.getStatus());
        }
    }

    private CorrectionResponse decide(AttendanceCorrection correction, CorrectionStatus decision, String note) {
        correction.setStatus(decision);
        correction.setReviewNote(note);
        correction.setReviewedBy(currentUserProvider.getPrincipal().getId());
        correction.setDecidedAt(LocalDateTime.now(clock));
        notificationService.notify(correction.getRequestedBy(), NotificationType.ATTENDANCE_CORRECTION,
                "Your attendance correction for " + correction.getAttendanceDate() + " has been "
                        + decision.name().toLowerCase(Locale.ROOT) + ".");
        return CorrectionResponse.from(correction);
    }

    private void assertCanAskAbout(Enrollment enrollment) {
        if (currentUserProvider.isTeacher()) {
            TeacherRecordPolicy.assertCanRecord(currentUserProvider, enrollment, "request corrections");
        } else {
            StudentAccessPolicy.assertCanView(currentUserProvider, enrollment.getStudent().getId());
        }
    }

    private void assertCanSee(Enrollment enrollment) {
        if (currentUserProvider.isTeacher()) {
            TeacherRecordPolicy.assertCanRead(currentUserProvider, enrollment);
        } else {
            StudentAccessPolicy.assertCanView(currentUserProvider, enrollment.getStudent().getId());
        }
    }

    private boolean isOwnRequest(AttendanceCorrection correction) {
        return correction.getRequestedBy().equals(currentUserProvider.getPrincipal().getId());
    }

    private static ApiException notFound(Long id) {
        return ApiException.notFound("Attendance correction " + id + " was not found");
    }
}
