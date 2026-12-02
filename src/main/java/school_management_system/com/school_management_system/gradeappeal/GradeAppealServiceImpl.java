package school_management_system.com.school_management_system.gradeappeal;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import school_management_system.com.school_management_system.academicyear.AcademicYearGuard;
import school_management_system.com.school_management_system.common.exception.ApiException;
import school_management_system.com.school_management_system.common.response.PageResponse;
import school_management_system.com.school_management_system.common.response.Paging;
import school_management_system.com.school_management_system.common.security.CurrentUserProvider;
import school_management_system.com.school_management_system.common.security.TeacherRecordPolicy;
import school_management_system.com.school_management_system.grade.Grade;
import school_management_system.com.school_management_system.grade.GradeRepository;
import school_management_system.com.school_management_system.notification.NotificationService;
import school_management_system.com.school_management_system.notification.NotificationText;
import school_management_system.com.school_management_system.notification.NotificationType;
import school_management_system.com.school_management_system.student.Student;
import school_management_system.com.school_management_system.student.StudentRepository;

@Service
public class GradeAppealServiceImpl implements GradeAppealService {

    private static final Sort NEWEST_FIRST = Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"));

    private final GradeAppealRepository appealRepository;
    private final GradeRepository gradeRepository;
    private final StudentRepository studentRepository;
    private final CurrentUserProvider currentUserProvider;
    private final AcademicYearGuard academicYearGuard;
    private final NotificationService notificationService;
    private final Clock clock;

    public GradeAppealServiceImpl(
            GradeAppealRepository appealRepository,
            GradeRepository gradeRepository,
            StudentRepository studentRepository,
            CurrentUserProvider currentUserProvider,
            AcademicYearGuard academicYearGuard,
            NotificationService notificationService,
            Clock clock) {
        this.appealRepository = appealRepository;
        this.gradeRepository = gradeRepository;
        this.studentRepository = studentRepository;
        this.currentUserProvider = currentUserProvider;
        this.academicYearGuard = academicYearGuard;
        this.notificationService = notificationService;
        this.clock = clock;
    }

    @Override
    @Transactional
    public GradeAppealResponse create(GradeAppealRequest request) {
        Long studentId = currentUserProvider.getOwnStudentId();
        // Missing, someone else's and unpublished grades all answer the same way.
        Grade grade = gradeRepository.findByIdForUpdate(request.gradeId())
                .filter(g -> g.getEnrollment().getStudent().getId().equals(studentId))
                .filter(g -> g.getStatus().isVisible())
                .orElseThrow(() -> ApiException.notFound("Grade " + request.gradeId() + " was not found"));
        academicYearGuard.assertOpen(grade.getEnrollment().getTerm());
        if (appealRepository.existsByGradeIdAndStatus(grade.getId(), GradeAppealStatus.PENDING)) {
            throw ApiException.conflict("This grade already has an appeal waiting for a decision");
        }

        GradeAppeal appeal = new GradeAppeal();
        appeal.setGradeId(grade.getId());
        appeal.setStudentId(studentId);
        appeal.setRequestedBy(currentUserProvider.getPrincipal().getId());
        appeal.setReason(request.reason().trim());
        appeal.setCreatedAt(LocalDateTime.now(clock));
        return toResponse(appealRepository.save(appeal));
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<GradeAppealResponse> getAll(GradeAppealStatus status, int page, int size) {
        Pageable pageable = Paging.of(page, size, NEWEST_FIRST);
        Set<GradeAppealStatus> statuses = status != null
                ? Set.of(status) : EnumSet.allOf(GradeAppealStatus.class);
        Page<GradeAppeal> appeals;
        if (currentUserProvider.isStudent()) {
            appeals = appealRepository.findByStudentIdInAndStatusIn(
                    Set.of(currentUserProvider.getOwnStudentId()), statuses, pageable);
        } else if (currentUserProvider.isParent()) {
            appeals = appealRepository.findByStudentIdInAndStatusIn(
                    currentUserProvider.getOwnStudentIds(), statuses, pageable);
        } else if (currentUserProvider.isTeacher()) {
            appeals = appealRepository.findDecidableByTeacher(currentUserProvider.getOwnTeacherId(),
                    currentUserProvider.isSubjectWideTeacherScope(), LocalDate.now(clock), statuses, pageable);
        } else {
            appeals = appealRepository.findByStatusIn(statuses, pageable);
        }
        return PageResponse.from(appeals.map(this::toResponse));
    }

    @Override
    @Transactional
    public GradeAppealResponse accept(Long id, GradeAppealDecisionRequest request) {
        return decide(id, GradeAppealStatus.ACCEPTED, request);
    }

    @Override
    @Transactional
    public GradeAppealResponse reject(Long id, GradeAppealDecisionRequest request) {
        return decide(id, GradeAppealStatus.REJECTED, request);
    }

    @Override
    @Transactional
    public GradeAppealResponse withdraw(Long id) {
        GradeAppeal appeal = appealRepository.findByIdForUpdate(id)
                .filter(a -> a.getStudentId().equals(currentUserProvider.getOwnStudentId()))
                .orElseThrow(() -> ApiException.notFound("Appeal " + id + " was not found"));
        assertPending(appeal);
        appeal.setStatus(GradeAppealStatus.WITHDRAWN);
        appeal.setDecidedAt(LocalDateTime.now(clock));
        return toResponse(appeal);
    }

    //   ========================= Private Helper Methods ========================

    private GradeAppealResponse decide(Long id, GradeAppealStatus decision, GradeAppealDecisionRequest request) {
        GradeAppeal appeal = appealRepository.findByIdForUpdate(id)
                .orElseThrow(() -> ApiException.notFound("Appeal " + id + " was not found"));
        Optional<Grade> grade = gradeRepository.findById(appeal.getGradeId());
        if (currentUserProvider.isTeacher()) {
            TeacherRecordPolicy.assertCanRecord(currentUserProvider,
                    grade.orElseThrow(() -> new AccessDeniedException("Only an administrator can decide this appeal"))
                            .getEnrollment(),
                    "decide appeals");
        }
        assertPending(appeal);
        // Accepting promises a correction, which a closed year no longer allows.
        if (decision == GradeAppealStatus.ACCEPTED) {
            academicYearGuard.assertOpen(grade
                    .orElseThrow(() -> ApiException.conflict("The grade no longer exists"))
                    .getEnrollment().getTerm());
        }
        appeal.setStatus(decision);
        appeal.setDecisionNote(request.note().trim());
        appeal.setDecidedBy(currentUserProvider.getPrincipal().getId());
        appeal.setDecidedAt(LocalDateTime.now(clock));
        notifyStudent(appeal);
        return toResponse(appeal);
    }

    private void assertPending(GradeAppeal appeal) {
        if (appeal.getStatus() != GradeAppealStatus.PENDING) {
            throw ApiException.conflict("This appeal is already " + appeal.getStatus());
        }
    }

    private void notifyStudent(GradeAppeal appeal) {
        studentRepository.findById(appeal.getStudentId())
                .map(Student::getUser)
                .ifPresent(user -> notificationService.notify(user.getId(), NotificationType.GRADE_APPEAL_DECIDED,
                        "Your grade appeal was "
                                + (appeal.getStatus() == GradeAppealStatus.ACCEPTED ? "accepted" : "rejected") + "."
                                + NotificationText.reason(appeal.getDecisionNote(), 300)));
    }

    private GradeAppealResponse toResponse(GradeAppeal appeal) {
        Grade grade = gradeRepository.findById(appeal.getGradeId())
                .filter(g -> g.getStatus().isVisible())
                .orElse(null);
        return new GradeAppealResponse(appeal.getId(), appeal.getGradeId(), appeal.getStudentId(),
                grade == null ? null : grade.getEnrollment().recordedSubjectName(),
                grade == null ? null : grade.getExamType(),
                grade == null ? null : grade.getExamDate(),
                grade == null ? null : grade.getScore(),
                appeal.getReason(), appeal.getStatus(), appeal.getDecisionNote(), appeal.getDecidedAt(),
                appeal.getCreatedAt());
    }
}
