package school_management_system.com.school_management_system.grade;

import java.time.Clock;
import java.util.function.Consumer;
import java.util.Optional;
import java.util.Locale;
import java.util.EnumSet;
import school_management_system.com.school_management_system.academicyear.AcademicYearGuard;
import java.util.Collection;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import school_management_system.com.school_management_system.common.exception.ApiException;
import school_management_system.com.school_management_system.common.response.PageResponse;
import school_management_system.com.school_management_system.common.response.Paging;
import school_management_system.com.school_management_system.common.security.TeacherRecordPolicy;
import school_management_system.com.school_management_system.common.security.CurrentUserProvider;
import school_management_system.com.school_management_system.enrollment.Enrollment;
import school_management_system.com.school_management_system.enrollment.EnrollmentNotFoundException;
import school_management_system.com.school_management_system.enrollment.EnrollmentRepository;
import school_management_system.com.school_management_system.student.Student;
import school_management_system.com.school_management_system.subject.Subject;

@Service
public class GradeServiceImpl implements GradeService {

    private final GradeRepository gradeRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final CurrentUserProvider currentUserProvider;
    private final AcademicYearGuard academicYearGuard;
    private final GradeMarker gradeMarker;
    private final GradeWorkflow workflow;
    private final Clock clock;

    public GradeServiceImpl(
            GradeRepository gradeRepository,
            EnrollmentRepository enrollmentRepository,
            ApplicationEventPublisher eventPublisher,
            CurrentUserProvider currentUserProvider,
            AcademicYearGuard academicYearGuard,
            GradeMarker gradeMarker,
            GradeWorkflow workflow,
            Clock clock) {
        this.gradeRepository = gradeRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.eventPublisher = eventPublisher;
        this.currentUserProvider = currentUserProvider;
        this.academicYearGuard = academicYearGuard;
        this.gradeMarker = gradeMarker;
        this.workflow = workflow;
        this.clock = clock;
    }

    @Override
    @Transactional
    public GradeResponse create(GradeRequest request) {
        Enrollment enrollment = findEnrollment(request.getEnrollmentId());
        assertTeacherCanRecord(enrollment);
        assertNotAlreadyGraded(enrollment.getId(), request.getExamType(), request.getExamDate());

        Grade grade = new Grade();
        grade.setEnrollment(enrollment);
        grade.setClassRoom(enrollment.getStudent().getClassRoom());
        grade.setExamType(request.getExamType());
        grade.setScore(request.getScore());
        grade.setExamDate(request.getExamDate());
        prepare(grade, request.getDraft());

        Grade saved = gradeRepository.save(grade);
        announceNew(saved);
        return gradeMarker.toResponse(saved);
    }

    @Override
    @Transactional
    public List<GradeResponse> createBulk(BulkGradeRequest request) {
        List<Long> enrollmentIds = request.getEntries().stream()
                .map(BulkGradeEntry::getEnrollmentId)
                .toList();
        Map<Long, Enrollment> enrollmentsById = findEnrollments(enrollmentIds);
        assertSingleSubject(enrollmentsById.values());
        if (enrollmentsById.size() != enrollmentIds.size()) {
            throw ApiException.badRequest("Each enrollment may appear only once");
        }
        enrollmentsById.values().forEach(this::assertTeacherCanRecord);
        enrollmentIds.forEach(id -> assertNotAlreadyGraded(id, request.getExamType(), request.getExamDate()));

        List<Grade> grades = request.getEntries().stream()
                .map(entry -> {
                    Grade grade = new Grade();
                    Enrollment enrollment = enrollmentsById.get(entry.getEnrollmentId());
                    grade.setEnrollment(enrollment);
                    grade.setClassRoom(enrollment.getStudent().getClassRoom());
                    grade.setExamType(request.getExamType());
                    grade.setScore(entry.getScore());
                    grade.setExamDate(request.getExamDate());
                    prepare(grade, request.getDraft());
                    return grade;
                })
                .toList();

        List<Grade> saved = gradeRepository.saveAll(grades);
        saved.forEach(this::announceNew);
        return saved.stream().map(gradeMarker::toResponse).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public GradeResponse getById(Long id) {
        Grade grade = gradeRepository.findById(id)
                .orElseThrow(() -> new GradeNotFoundException(id));
        assertCanAccess(grade.getEnrollment().getStudent().getId());
        TeacherRecordPolicy.assertCanRead(currentUserProvider, grade.getEnrollment());
        // An unpublished grade does not exist yet as far as families are concerned.
        if (!grade.getStatus().isVisible() && (currentUserProvider.isStudent() || currentUserProvider.isParent())) {
            throw new GradeNotFoundException(id);
        }
        return gradeMarker.toResponse(grade);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<GradeResponse> getAll(GradeStatus status, int page, int size) {
        Pageable pageable = Paging.of(page, size, Sort.by("id"));
        Set<GradeStatus> wanted = status != null ? Set.of(status) : EnumSet.allOf(GradeStatus.class);
        Set<GradeStatus> published = wanted.stream().filter(GradeStatus::isVisible).collect(Collectors.toSet());
        Page<Grade> gradePage;
        if (currentUserProvider.isStudent()) {
            gradePage = gradeRepository.findByEnrollment_Student_IdAndStatusIn(
                    currentUserProvider.getOwnStudentId(), published, pageable);
        } else if (currentUserProvider.isParent()) {
            gradePage = gradeRepository.findByEnrollment_Student_IdInAndStatusIn(
                    currentUserProvider.getOwnStudentIds(), published, pageable);
        } else if (currentUserProvider.isTeacher()) {
            gradePage = gradeRepository.findVisibleToTeacher(currentUserProvider.getOwnTeacherId(),
                    currentUserProvider.isSubjectWideTeacherScope(), LocalDate.now(clock), wanted, pageable);
        } else {
            gradePage = gradeRepository.findByStatusIn(wanted, pageable);
        }
        Page<GradeResponse> responsePage = gradePage.map(gradeMarker::toResponse);
        return PageResponse.from(responsePage);
    }

    @Override
    @Transactional
    public GradeResponse update(Long id, GradeRequest request) {
        Grade grade = lockGrade(id);

        // Authorize against the stored record, never against what the caller sent.
        assertTeacherCanRecord(grade.getEnrollment());
        Enrollment enrollment = findEnrollment(request.getEnrollmentId());
        if (!enrollment.getId().equals(grade.getEnrollment().getId())) {
            throw ApiException.badRequest("A grade cannot be moved to another enrollment");
        }
        boolean examChanged = request.getExamType() != grade.getExamType()
                || !request.getExamDate().equals(grade.getExamDate());
        boolean scoreChanged = !Objects.equals(grade.getScore(), request.getScore());
        if (scoreChanged || examChanged) {
            assertEditable(grade, request.getReason());
        }
        if (examChanged) {
            assertNotAlreadyGraded(enrollment.getId(), request.getExamType(), request.getExamDate());
        }
        Integer oldScore = grade.getScore();

        grade.setExamType(request.getExamType());
        grade.setScore(request.getScore());
        grade.setExamDate(request.getExamDate());
        if (scoreChanged && grade.getStatus().isVisible()) {
            gradeMarker.fix(grade);
        }

        Grade saved = gradeRepository.save(grade);
        if (scoreChanged || examChanged) {
            workflow.record(saved, GradeAction.CORRECTED, oldScore, saved.getStatus(), request.getReason());
        }
        if (scoreChanged && saved.getStatus().isVisible()) {
            eventPublisher.publishEvent(toGradeEvent(saved, true));
        }
        return gradeMarker.toResponse(saved);
    }

    @Override
    @Transactional
    public void delete(Long id) {
        gradeRepository.findByIdForUpdate(id).ifPresent(grade -> {
            academicYearGuard.assertOpen(grade.getEnrollment().getTerm());
            if (grade.getStatus().isVisible()) {
                throw ApiException.conflict("A published grade cannot be deleted; return it for correction first");
            }
            workflow.record(grade, GradeAction.DELETED, grade.getScore(), grade.getStatus(), null);
        });
        gradeRepository.deleteById(id);
    }

    @Override
    @Transactional
    public List<GradeResponse> submit(GradeIdsRequest request) {
        return change(request, GradeAction.SUBMITTED, EnumSet.of(GradeStatus.DRAFT), grade -> {
            assertTeacherCanRecord(grade.getEnrollment());
            grade.setStatus(GradeStatus.SUBMITTED);
        });
    }

    @Override
    @Transactional
    public List<GradeResponse> publish(GradeIdsRequest request) {
        return change(request, GradeAction.PUBLISHED, EnumSet.of(GradeStatus.DRAFT, GradeStatus.SUBMITTED), grade -> {
            workflow.markPublished(grade);
            gradeMarker.fix(grade);
            eventPublisher.publishEvent(toGradePostedEvent(grade));
        });
    }

    @Override
    @Transactional
    public List<GradeResponse> returnForCorrection(GradeIdsRequest request) {
        requireReason(request);
        return change(request, GradeAction.RETURNED,
                EnumSet.of(GradeStatus.SUBMITTED, GradeStatus.PUBLISHED), grade -> {
                    grade.setStatus(GradeStatus.DRAFT);
                    grade.setPublishedAt(null);
                    grade.setPublishedBy(null);
                    workflow.notifyReturned(grade, request.reason());
                });
    }

    @Override
    @Transactional
    public List<GradeResponse> lock(GradeIdsRequest request) {
        return change(request, GradeAction.LOCKED, EnumSet.of(GradeStatus.PUBLISHED),
                grade -> grade.setStatus(GradeStatus.LOCKED));
    }

    @Override
    @Transactional
    public List<GradeResponse> unlock(GradeIdsRequest request) {
        requireReason(request);
        return change(request, GradeAction.UNLOCKED, EnumSet.of(GradeStatus.LOCKED),
                grade -> grade.setStatus(GradeStatus.PUBLISHED));
    }

    @Override
    @Transactional(readOnly = true)
    public List<GradeHistoryResponse> getHistory(Long id) {
        Optional<Grade> grade = gradeRepository.findById(id);
        if (currentUserProvider.isTeacher()) {
            // Teachers see the history of grades they may read; that of a deleted grade is for administrators.
            Grade existing = grade.orElseThrow(() -> new GradeNotFoundException(id));
            TeacherRecordPolicy.assertCanRead(currentUserProvider, existing.getEnrollment());
        }
        List<GradeHistoryResponse> history = workflow.historyOf(id);
        if (grade.isEmpty() && history.isEmpty()) {
            throw new GradeNotFoundException(id);
        }
        return history;
    }

    //   ========================= Private Helper Methods ========================

    private void assertCanAccess(Long studentId) {
        if (currentUserProvider.isStudent() && !studentId.equals(currentUserProvider.getOwnStudentId())) {
            throw new AccessDeniedException("Students can only access their own grades");
        }
        if (currentUserProvider.isParent() && !currentUserProvider.getOwnStudentIds().contains(studentId)) {
            throw new AccessDeniedException("Parents can only access their own children's grades");
        }
    }

    private void assertTeacherCanRecord(Enrollment enrollment) {
        academicYearGuard.assertOpen(enrollment.getTerm());
        TeacherRecordPolicy.assertCanRecord(currentUserProvider, enrollment, "post grades");
    }

    private void assertNotAlreadyGraded(Long enrollmentId, ExamType examType, LocalDate examDate) {
        if (gradeRepository.existsByEnrollment_IdAndExamTypeAndExamDateAndLegacyDuplicateFalse(
                enrollmentId, examType, examDate)) {
            throw ApiException.conflict("A grade for this enrollment, exam type and date already exists; "
                    + "update it instead");
        }
    }

    private Enrollment findEnrollment(Long enrollmentId) {
        return enrollmentRepository.findById(enrollmentId)
                .orElseThrow(() -> new EnrollmentNotFoundException(enrollmentId));
    }

    private Map<Long, Enrollment> findEnrollments(List<Long> enrollmentIds) {
        List<Enrollment> enrollments = enrollmentRepository.findAllById(enrollmentIds);
        if (enrollments.size() != enrollmentIds.stream().distinct().count()) {
            Set<Long> foundIds = enrollments.stream().map(Enrollment::getId).collect(Collectors.toSet());
            Long missingId = enrollmentIds.stream().filter(id -> !foundIds.contains(id)).findFirst().orElseThrow();
            throw new EnrollmentNotFoundException(missingId);
        }
        return enrollments.stream().collect(Collectors.toMap(Enrollment::getId, enrollment -> enrollment));
    }

    private void assertSingleSubject(Collection<Enrollment> enrollments) {
        Set<Long> subjectIds = enrollments.stream().map(e -> e.getSubject().getId()).collect(Collectors.toSet());
        if (subjectIds.size() != 1) {
            throw new BulkGradeSubjectMismatchException();
        }
    }

    // A new grade is visible at once unless the school, or this request, wants it checked first.
    private void prepare(Grade grade, Boolean draft) {
        if (workflow.reviewRequired() || Boolean.TRUE.equals(draft)) {
            grade.setStatus(GradeStatus.DRAFT);
        } else {
            workflow.markPublished(grade);
            gradeMarker.fix(grade);
        }
    }

    private void announceNew(Grade grade) {
        workflow.record(grade, GradeAction.CREATED, null, null, null);
        if (grade.getStatus().isVisible()) {
            eventPublisher.publishEvent(toGradePostedEvent(grade));
        }
    }

    private void assertEditable(Grade grade, String reason) {
        switch (grade.getStatus()) {
            case DRAFT -> {
                // Free to change.
            }
            case SUBMITTED -> {
                if (currentUserProvider.isTeacher()) {
                    throw ApiException.conflict("The grade is waiting for review and cannot be changed now");
                }
            }
            case PUBLISHED -> {
                if (currentUserProvider.isTeacher() && workflow.reviewRequired()) {
                    throw ApiException.conflict("Ask an administrator to return the grade for correction");
                }
                if (reason == null || reason.isBlank()) {
                    throw ApiException.badRequest("A reason is required to correct a published grade");
                }
            }
            case LOCKED -> throw ApiException.conflict("The grade is locked");
        }
    }

    private void requireReason(GradeIdsRequest request) {
        if (request.reason() == null || request.reason().isBlank()) {
            throw ApiException.badRequest("A reason is required");
        }
    }

    /** All of the grades move, or none do. Rows are locked in id order. */
    private List<GradeResponse> change(
            GradeIdsRequest request, GradeAction action, Set<GradeStatus> from, Consumer<Grade> move) {
        return request.gradeIds().stream()
                .distinct()
                .sorted()
                .map(id -> {
                    Grade grade = lockGrade(id);
                    academicYearGuard.assertOpen(grade.getEnrollment().getTerm());
                    GradeStatus before = grade.getStatus();
                    if (!from.contains(before)) {
                        throw ApiException.conflict("Grade " + id + " is " + before + "; it cannot be "
                                + action.name().toLowerCase(Locale.ROOT));
                    }
                    move.accept(grade);
                    workflow.record(grade, action, grade.getScore(), before, request.reason());
                    return gradeMarker.toResponse(grade);
                })
                .toList();
    }

    private Grade lockGrade(Long id) {
        return gradeRepository.findByIdForUpdate(id).orElseThrow(() -> new GradeNotFoundException(id));
    }

    private GradePostedEvent toGradePostedEvent(Grade grade) {
        return toGradeEvent(grade, false);
    }

    private GradePostedEvent toGradeEvent(Grade grade, boolean updated) {
        Enrollment enrollment = grade.getEnrollment();
        Student student = enrollment.getStudent();
        Subject subject = enrollment.getSubject();

        return new GradePostedEvent(
                student.getId(),
                student.getEmail(),
                student.getFirstName(),
                student.getUser() != null ? student.getUser().getId() : null,
                subject.getName(),
                grade.getExamType(),
                grade.getScore(),
                gradeMarker.markOf(grade).letter(),
                grade.getExamDate(),
                updated);
    }
}
