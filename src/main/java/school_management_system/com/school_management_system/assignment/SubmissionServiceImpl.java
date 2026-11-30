package school_management_system.com.school_management_system.assignment;

import java.util.Optional;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

import school_management_system.com.school_management_system.common.response.ListOrder;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import school_management_system.com.school_management_system.common.security.CurrentUserProvider;
import school_management_system.com.school_management_system.enrollment.EnrollmentRepository;
import school_management_system.com.school_management_system.enrollment.EnrollmentStatus;
import school_management_system.com.school_management_system.enrollment.StudentSummary;
import school_management_system.com.school_management_system.student.Student;
import school_management_system.com.school_management_system.student.StudentNotFoundException;
import school_management_system.com.school_management_system.student.StudentRepository;

@Service
public class SubmissionServiceImpl implements SubmissionService {

    private final SubmissionRepository submissionRepository;
    private final AssignmentRepository assignmentRepository;
    private final StudentRepository studentRepository;
    private final CurrentUserProvider currentUserProvider;
    private final EnrollmentRepository enrollmentRepository;
    private final AssignmentAccess access;
    private final SubmissionAttemptRepository attemptRepository;
    private final SubmissionResponses responses;
    private final Clock clock;

    public SubmissionServiceImpl(
            SubmissionRepository submissionRepository,
            AssignmentRepository assignmentRepository,
            StudentRepository studentRepository,
            CurrentUserProvider currentUserProvider,
            EnrollmentRepository enrollmentRepository,
            AssignmentAccess access,
            SubmissionAttemptRepository attemptRepository,
            SubmissionResponses responses,
            Clock clock) {
        this.submissionRepository = submissionRepository;
        this.assignmentRepository = assignmentRepository;
        this.studentRepository = studentRepository;
        this.currentUserProvider = currentUserProvider;
        this.enrollmentRepository = enrollmentRepository;
        this.access = access;
        this.attemptRepository = attemptRepository;
        this.responses = responses;
        this.clock = clock;
    }

    @Override
    @Transactional
    public SubmissionResponse submit(Long assignmentId, SubmissionRequest request) {
        Assignment assignment = findAssignment(assignmentId);
        // Students are not told that a draft exists.
        if (assignment.isDraft()) {
            throw new AssignmentNotFoundException(assignmentId);
        }
        Long studentId = currentUserProvider.getOwnStudentId();
        if (!enrollmentRepository.existsByStudent_IdAndSubject_IdAndStatus(
                studentId, assignment.getSubject().getId(), EnrollmentStatus.ACTIVE)) {
            throw new AccessDeniedException("You can only submit assignments for subjects you are enrolled in");
        }

        Optional<Submission> earlier = submissionRepository.findForUpdate(assignmentId, studentId);
        Submission submission;
        if (earlier.isEmpty()) {
            submission = new Submission();
            submission.setAssignment(assignment);
            submission.setStudent(findStudent(studentId));
        } else {
            submission = earlier.get();
            if (submission.getReviewState() != ReviewState.RETURNED) {
                throw new AlreadySubmittedException(assignmentId);
            }
            archive(submission);
        }
        LocalDateTime now = LocalDateTime.now(clock);
        submission.setContent(request.getContent());
        submission.setSubmittedAt(now);
        submission.setStatus(now.toLocalDate().isAfter(submission.deadline())
                ? SubmissionStatus.LATE
                : SubmissionStatus.ON_TIME);

        Submission saved = submissionRepository.save(submission);
        return responses.of(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<SubmissionResponse> getForAssignment(Long assignmentId) {
        Assignment assignment = findAssignment(assignmentId);

        if (currentUserProvider.isTeacher()
                && !currentUserProvider.teacherTeachesSubject(assignment.getSubject().getId())) {
            throw new AccessDeniedException("Teachers can only view submissions for subjects they teach");
        }

        if (assignment.isDraft()) {
            access.assertManages(assignment);
        }

        return submissionRepository.findByAssignment_Id(assignmentId).stream()
                .filter(access::canReview)
                .map(responses::of)
                .sorted(ListOrder.by(SubmissionResponse::getSubmittedAt, SubmissionResponse::getId))
                .toList();
    }

    //   ========================= Private Helper Methods ========================

    private void archive(Submission submission) {
        SubmissionAttempt attempt = new SubmissionAttempt();
        attempt.setSubmissionId(submission.getId());
        attempt.setAttempt(submission.getAttempt());
        attempt.setContent(submission.getContent());
        attempt.setSubmittedAt(submission.getSubmittedAt());
        attempt.setStatus(submission.getStatus());
        attempt.setScore(submission.getScore());
        attempt.setFeedback(submission.getFeedback());
        attempt.setReviewedBy(submission.getReviewedBy());
        attempt.setReviewedAt(submission.getReviewedAt());
        attemptRepository.save(attempt);

        submission.setAttempt(submission.getAttempt() + 1);
        submission.setReviewState(ReviewState.SUBMITTED);
        submission.setScore(null);
        submission.setFeedback(null);
        submission.setReviewedBy(null);
        submission.setReviewedAt(null);
    }

    private Assignment findAssignment(Long id) {
        return assignmentRepository.findById(id)
                .orElseThrow(() -> new AssignmentNotFoundException(id));
    }

    private Student findStudent(Long studentId) {
        return studentRepository.findById(studentId)
                .orElseThrow(() -> new StudentNotFoundException(studentId));
    }
}
