package school_management_system.com.school_management_system.assignment;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;

import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import school_management_system.com.school_management_system.common.exception.ApiException;
import school_management_system.com.school_management_system.common.response.PageResponse;
import school_management_system.com.school_management_system.common.response.Paging;
import school_management_system.com.school_management_system.common.security.CurrentUserProvider;
import school_management_system.com.school_management_system.notification.NotificationService;
import school_management_system.com.school_management_system.notification.NotificationType;
import school_management_system.com.school_management_system.user.User;

@Service
public class SubmissionReviewServiceImpl implements SubmissionReviewService {

    private final SubmissionRepository submissionRepository;
    private final SubmissionAttemptRepository attemptRepository;
    private final AttachmentRepository attachmentRepository;
    private final AssignmentAccess access;
    private final SubmissionResponses responses;
    private final CurrentUserProvider currentUserProvider;
    private final NotificationService notificationService;
    private final Clock clock;

    public SubmissionReviewServiceImpl(
            SubmissionRepository submissionRepository,
            SubmissionAttemptRepository attemptRepository,
            AttachmentRepository attachmentRepository,
            AssignmentAccess access,
            SubmissionResponses responses,
            CurrentUserProvider currentUserProvider,
            NotificationService notificationService,
            Clock clock) {
        this.submissionRepository = submissionRepository;
        this.attemptRepository = attemptRepository;
        this.attachmentRepository = attachmentRepository;
        this.access = access;
        this.responses = responses;
        this.currentUserProvider = currentUserProvider;
        this.notificationService = notificationService;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public SubmissionDetailResponse get(Long assignmentId, Long submissionId) {
        Submission submission = require(submissionRepository.findById(submissionId), assignmentId);
        access.assertCanViewSubmission(submission);
        return detail(submission);
    }

    @Override
    @Transactional(readOnly = true)
    public SubmissionDetailResponse getOwn(Long assignmentId) {
        return detail(submissionRepository
                .findByAssignment_IdAndStudent_Id(assignmentId, currentUserProvider.getOwnStudentId())
                .orElseThrow(() -> ApiException.notFound("You have not handed in this assignment")));
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<SubmissionResponse> getForStudent(Long studentId, int page, int size) {
        if ((currentUserProvider.isStudent() && !studentId.equals(currentUserProvider.getOwnStudentId()))
                || (currentUserProvider.isParent()
                        && !currentUserProvider.getOwnStudentIds().contains(studentId))) {
            throw new AccessDeniedException("You do not have access to this student's work");
        }
        return PageResponse.from(submissionRepository
                .findByStudent_Id(studentId, Paging.of(page, size, Sort.by(Sort.Direction.DESC, "id")))
                .map(responses::of));
    }

    @Override
    @Transactional
    public SubmissionResponse review(Long assignmentId, Long submissionId, ReviewRequest request) {
        Submission submission = require(submissionRepository.findByIdForUpdate(submissionId), assignmentId);
        access.assertCanReview(submission);
        BigDecimal maxScore = submission.getAssignment().getMaxScore();
        if (request.score() != null) {
            if (maxScore == null) {
                throw ApiException.badRequest("This assignment is not scored");
            }
            if (request.score().compareTo(maxScore) > 0) {
                throw ApiException.badRequest("score cannot be above " + maxScore.toPlainString());
            }
        } else if (maxScore != null) {
            throw ApiException.badRequest("score is required for this assignment");
        } else if (request.feedback() == null || request.feedback().isBlank()) {
            throw ApiException.badRequest("feedback is required");
        }
        submission.setScore(request.score());
        record(submission, ReviewState.GRADED, request.feedback(), "Your work was reviewed: ");
        return responses.of(submission);
    }

    @Override
    @Transactional
    public SubmissionResponse returnForResubmission(
            Long assignmentId, Long submissionId, ReturnRequest request) {
        Submission submission = require(submissionRepository.findByIdForUpdate(submissionId), assignmentId);
        access.assertCanReview(submission);
        if (request.resubmitBy() != null && request.resubmitBy().isBefore(LocalDate.now(clock))) {
            throw ApiException.badRequest("resubmitBy cannot be in the past");
        }
        submission.setScore(null);
        submission.setResubmitBy(request.resubmitBy());
        record(submission, ReviewState.RETURNED, request.feedback(), "Please hand in again: ");
        return responses.of(submission);
    }

    private void record(Submission submission, ReviewState state, String feedback, String notice) {
        submission.setReviewState(state);
        submission.setFeedback(feedback);
        submission.setReviewedBy(currentUserProvider.getPrincipal().getId());
        submission.setReviewedAt(LocalDateTime.now(clock));
        User student = submission.getStudent().getUser();
        if (student != null) {
            notificationService.notify(student.getId(), NotificationType.SUBMISSION_REVIEWED,
                    notice + submission.getAssignment().getTitle());
        }
    }

    private SubmissionDetailResponse detail(Submission submission) {
        return new SubmissionDetailResponse(
                responses.of(submission),
                attemptRepository.findBySubmissionIdOrderByAttemptAsc(submission.getId()).stream()
                        .map(AttemptResponse::from).toList(),
                attachmentRepository.findBySubmissionIdOrderByIdAsc(submission.getId()).stream()
                        .map(AttachmentResponse::from).toList());
    }

    private static Submission require(Optional<Submission> found, Long assignmentId) {
        return found.filter(submission -> submission.getAssignment().getId().equals(assignmentId))
                .orElseThrow(() -> ApiException.notFound("Submission not found"));
    }
}
