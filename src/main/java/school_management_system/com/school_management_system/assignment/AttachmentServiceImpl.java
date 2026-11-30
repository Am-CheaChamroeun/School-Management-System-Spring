package school_management_system.com.school_management_system.assignment;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import school_management_system.com.school_management_system.common.exception.ApiException;
import school_management_system.com.school_management_system.common.security.CurrentUserProvider;

@Service
public class AttachmentServiceImpl implements AttachmentService {

    private static final int MAX_FILES = 5;

    private final AssignmentRepository assignmentRepository;
    private final SubmissionRepository submissionRepository;
    private final AttachmentRepository attachmentRepository;
    private final AttachmentStore store;
    private final AssignmentAccess access;
    private final CurrentUserProvider currentUserProvider;
    private final Clock clock;

    public AttachmentServiceImpl(
            AssignmentRepository assignmentRepository,
            SubmissionRepository submissionRepository,
            AttachmentRepository attachmentRepository,
            AttachmentStore store,
            AssignmentAccess access,
            CurrentUserProvider currentUserProvider,
            Clock clock) {
        this.assignmentRepository = assignmentRepository;
        this.submissionRepository = submissionRepository;
        this.attachmentRepository = attachmentRepository;
        this.store = store;
        this.access = access;
        this.currentUserProvider = currentUserProvider;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public List<AttachmentResponse> getForAssignment(Long assignmentId) {
        access.assertCanView(assignment(assignmentRepository.findById(assignmentId), assignmentId));
        return attachmentRepository.findByAssignmentIdOrderByIdAsc(assignmentId).stream()
                .map(AttachmentResponse::from).toList();
    }

    @Override
    @Transactional
    public AttachmentResponse addToAssignment(Long assignmentId, MultipartFile file) {
        // The lock makes the file limit hold when uploads arrive together.
        access.assertManages(assignment(assignmentRepository.findByIdForUpdate(assignmentId), assignmentId));
        assertRoom(attachmentRepository.countByAssignmentId(assignmentId));
        return AttachmentResponse.from(store.add(file, assignmentId, null, null));
    }

    @Override
    @Transactional(readOnly = true)
    public AttachmentContent downloadFromAssignment(Long assignmentId, Long attachmentId) {
        access.assertCanView(assignment(assignmentRepository.findById(assignmentId), assignmentId));
        return store.read(find(attachmentId, attachment -> assignmentId.equals(attachment.getAssignmentId())));
    }

    @Override
    @Transactional
    public void removeFromAssignment(Long assignmentId, Long attachmentId) {
        access.assertManages(assignment(assignmentRepository.findByIdForUpdate(assignmentId), assignmentId));
        store.remove(find(attachmentId, attachment -> assignmentId.equals(attachment.getAssignmentId())));
    }

    @Override
    @Transactional
    public AttachmentResponse addToSubmission(Long assignmentId, Long submissionId, MultipartFile file) {
        Submission submission = ownOpenSubmission(assignmentId, submissionId);
        assertRoom(attachmentRepository.countBySubmissionIdAndAttempt(submissionId, submission.getAttempt()));
        Attachment attachment = store.add(file, null, submissionId, submission.getAttempt());
        // A file handed in after the deadline makes the work late.
        if (LocalDate.now(clock).isAfter(submission.deadline())) {
            submission.setStatus(SubmissionStatus.LATE);
        }
        return AttachmentResponse.from(attachment);
    }

    @Override
    @Transactional(readOnly = true)
    public AttachmentContent downloadFromSubmission(Long assignmentId, Long submissionId, Long attachmentId) {
        access.assertCanViewSubmission(
                submission(submissionRepository.findById(submissionId), assignmentId));
        return store.read(find(attachmentId, attachment -> submissionId.equals(attachment.getSubmissionId())));
    }

    @Override
    @Transactional
    public void removeFromSubmission(Long assignmentId, Long submissionId, Long attachmentId) {
        Submission submission = ownOpenSubmission(assignmentId, submissionId);
        Attachment attachment = find(attachmentId, found -> submissionId.equals(found.getSubmissionId()));
        if (attachment.getAttempt() != submission.getAttempt()) {
            throw ApiException.conflict("Files of an earlier attempt are kept");
        }
        // Taking a file away after the deadline would change late work unnoticed.
        if (LocalDate.now(clock).isAfter(submission.deadline())) {
            throw ApiException.conflict("Files cannot be removed after the deadline");
        }
        store.remove(attachment);
    }

    private Submission ownOpenSubmission(Long assignmentId, Long submissionId) {
        Submission submission = submission(submissionRepository.findByIdForUpdate(submissionId), assignmentId);
        if (!submission.getStudent().getId().equals(currentUserProvider.getOwnStudentId())) {
            throw new AccessDeniedException("You can only change files of your own work");
        }
        if (submission.getReviewState() != ReviewState.SUBMITTED) {
            throw ApiException.conflict(submission.getReviewState() == ReviewState.RETURNED
                    ? "Hand in again first, then add files"
                    : "Reviewed work cannot be changed");
        }
        return submission;
    }

    private Attachment find(Long attachmentId, Predicate<Attachment> belongs) {
        return attachmentRepository.findById(attachmentId)
                .filter(belongs)
                .orElseThrow(() -> ApiException.notFound("Attachment not found"));
    }

    private static void assertRoom(long count) {
        if (count >= MAX_FILES) {
            throw ApiException.conflict("At most " + MAX_FILES + " files can be attached");
        }
    }

    private static Assignment assignment(Optional<Assignment> found, Long id) {
        return found.orElseThrow(() -> new AssignmentNotFoundException(id));
    }

    private static Submission submission(Optional<Submission> found, Long assignmentId) {
        return found.filter(submission -> submission.getAssignment().getId().equals(assignmentId))
                .orElseThrow(() -> ApiException.notFound("Submission not found"));
    }
}
