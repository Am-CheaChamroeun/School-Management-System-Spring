package school_management_system.com.school_management_system.assignment;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import school_management_system.com.school_management_system.academicyear.AcademicYearGuard;
import school_management_system.com.school_management_system.common.exception.ApiException;
import school_management_system.com.school_management_system.common.security.CurrentUserProvider;
import school_management_system.com.school_management_system.common.security.TeacherRecordPolicy;
import school_management_system.com.school_management_system.enrollment.Enrollment;
import school_management_system.com.school_management_system.enrollment.EnrollmentRepository;
import school_management_system.com.school_management_system.enrollment.EnrollmentStatus;
import school_management_system.com.school_management_system.enrollment.StudentSummary;
import school_management_system.com.school_management_system.grade.ExamType;
import school_management_system.com.school_management_system.grade.Grade;
import school_management_system.com.school_management_system.grade.GradeRepository;
import school_management_system.com.school_management_system.grade.GradeRequest;
import school_management_system.com.school_management_system.grade.GradeService;
import school_management_system.com.school_management_system.grade.GradeStatus;

@Service
public class GradebookServiceImpl implements GradebookService {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private final AssignmentRepository assignmentRepository;
    private final SubmissionRepository submissionRepository;
    private final AssignmentGradeRepository linkRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final GradeRepository gradeRepository;
    private final GradeService gradeService;
    private final AssignmentAccess access;
    private final AcademicYearGuard academicYearGuard;
    private final CurrentUserProvider currentUserProvider;
    private final Clock clock;

    public GradebookServiceImpl(
            AssignmentRepository assignmentRepository,
            SubmissionRepository submissionRepository,
            AssignmentGradeRepository linkRepository,
            EnrollmentRepository enrollmentRepository,
            GradeRepository gradeRepository,
            GradeService gradeService,
            AssignmentAccess access,
            AcademicYearGuard academicYearGuard,
            CurrentUserProvider currentUserProvider,
            Clock clock) {
        this.assignmentRepository = assignmentRepository;
        this.submissionRepository = submissionRepository;
        this.linkRepository = linkRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.gradeRepository = gradeRepository;
        this.gradeService = gradeService;
        this.access = access;
        this.academicYearGuard = academicYearGuard;
        this.currentUserProvider = currentUserProvider;
        this.clock = clock;
    }

    private enum Outcome {
        CREATED, UPDATED, UNCHANGED
    }

    /** A reason this one submission is left alone; the others still go through. */
    private static final class Skip extends RuntimeException {
        Skip(String reason) {
            super(reason, null, false, false);
        }
    }

    @Override
    @Transactional
    public GradebookResponse send(Long assignmentId, GradebookRequest request) {
        // Locked, so two sends of the same assignment run one after the other.
        Assignment assignment = assignmentRepository.findByIdForUpdate(assignmentId)
                .orElseThrow(() -> new AssignmentNotFoundException(assignmentId));
        access.assertManages(assignment);
        if (assignment.isDraft()) {
            throw ApiException.conflict("Publish the assignment first");
        }
        if (assignment.getMaxScore() == null) {
            throw ApiException.conflict("This assignment is not scored, so it has no marks to send");
        }
        ExamType examType = request == null || request.examType() == null
                ? ExamType.ASSIGNMENT : request.examType();
        LocalDate examDate = request == null || request.examDate() == null
                ? assignment.getDueDate() : request.examDate();

        int created = 0;
        int updated = 0;
        int unchanged = 0;
        List<GradebookResponse.Skipped> skipped = new ArrayList<>();
        List<Submission> submissions = submissionRepository.findByAssignment_Id(assignmentId).stream()
                .sorted(Comparator.comparing(Submission::getId))
                .toList();
        for (Submission submission : submissions) {
            try {
                switch (sendOne(assignment, submission, examType, examDate)) {
                    case CREATED -> created++;
                    case UPDATED -> updated++;
                    case UNCHANGED -> unchanged++;
                }
            } catch (Skip skip) {
                var student = submission.getStudent();
                skipped.add(new GradebookResponse.Skipped(submission.getId(),
                        new StudentSummary(student.getId(), student.getFirstName(), student.getLastName()),
                        skip.getMessage()));
            }
        }
        return new GradebookResponse(created, updated, unchanged, skipped);
    }

    // Everything the grade service would refuse is checked here first: a refusal
    // from inside it would roll back the whole send.
    private Outcome sendOne(Assignment assignment, Submission submission, ExamType examType, LocalDate examDate) {
        if (submission.getReviewState() != ReviewState.GRADED || submission.getScore() == null) {
            throw new Skip("Not marked yet");
        }
        int score = submission.getScore().multiply(HUNDRED)
                .divide(assignment.getMaxScore(), 0, RoundingMode.HALF_UP)
                .intValueExact();
        Optional<AssignmentGrade> existing = linkRepository.findBySubmissionId(submission.getId());
        if (existing.isPresent()) {
            return updateGrade(existing.get(), submission, score);
        }

        Enrollment enrollment = enrollmentRepository
                .findByStudent_IdAndSubject_IdAndStatusOrderByIdDesc(submission.getStudent().getId(),
                        assignment.getSubject().getId(), EnrollmentStatus.ACTIVE)
                .stream()
                .filter(e -> e.getTerm() == null || !examDate.isBefore(e.getTerm().getStartDate())
                        && !examDate.isAfter(e.getTerm().getEndDate()))
                .findFirst()
                .orElseThrow(() -> new Skip("No active enrollment in a term containing " + examDate));
        assertMayRecord(enrollment);
        if (gradeRepository.existsByEnrollment_IdAndExamTypeAndExamDateAndLegacyDuplicateFalse(
                enrollment.getId(), examType, examDate)) {
            throw new Skip("A " + examType + " grade dated " + examDate + " already exists");
        }
        Long gradeId = gradeService.create(gradeRequest(enrollment.getId(), examType, score, examDate)).getId();

        AssignmentGrade link = new AssignmentGrade();
        link.setSubmissionId(submission.getId());
        link.setGradeId(gradeId);
        stamp(link, submission);
        linkRepository.save(link);
        return Outcome.CREATED;
    }

    private Outcome updateGrade(AssignmentGrade link, Submission submission, int score) {
        Grade grade = gradeRepository.findByIdForUpdate(link.getGradeId())
                .orElseThrow(() -> new Skip("The linked grade no longer exists"));
        if (grade.getScore() != null && grade.getScore() == score) {
            return Outcome.UNCHANGED;
        }
        if (grade.getStatus() != GradeStatus.DRAFT) {
            throw new Skip("The grade is " + grade.getStatus() + "; it must be returned for correction first");
        }
        assertMayRecord(grade.getEnrollment());
        gradeService.update(grade.getId(), gradeRequest(grade.getEnrollment().getId(), grade.getExamType(),
                score, grade.getExamDate()));
        stamp(link, submission);
        return Outcome.UPDATED;
    }

    private void assertMayRecord(Enrollment enrollment) {
        try {
            academicYearGuard.assertOpen(enrollment.getTerm());
            TeacherRecordPolicy.assertCanRecord(currentUserProvider, enrollment, "post grades");
        } catch (ApiException | AccessDeniedException refused) {
            throw new Skip(refused.getMessage());
        }
    }

    private GradeRequest gradeRequest(Long enrollmentId, ExamType examType, int score, LocalDate examDate) {
        GradeRequest request = new GradeRequest();
        request.setEnrollmentId(enrollmentId);
        request.setExamType(examType);
        request.setScore(score);
        request.setExamDate(examDate);
        request.setDraft(true);
        return request;
    }

    private void stamp(AssignmentGrade link, Submission submission) {
        link.setSourceScore(submission.getScore());
        link.setSyncedBy(currentUserProvider.getUserIdOrNull());
        link.setSyncedAt(LocalDateTime.now(clock));
    }
}
