package school_management_system.com.school_management_system.assignment;

import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

import school_management_system.com.school_management_system.common.security.CurrentUserProvider;
import school_management_system.com.school_management_system.enrollment.EnrollmentRepository;
import school_management_system.com.school_management_system.enrollment.EnrollmentStatus;

/** Who may see and change assignments and the work handed in for them. */
@Component
public class AssignmentAccess {

    private final CurrentUserProvider currentUserProvider;
    private final EnrollmentRepository enrollmentRepository;

    public AssignmentAccess(CurrentUserProvider currentUserProvider, EnrollmentRepository enrollmentRepository) {
        this.currentUserProvider = currentUserProvider;
        this.enrollmentRepository = enrollmentRepository;
    }

    public void assertCanView(Assignment assignment) {
        Long subjectId = assignment.getSubject().getId();
        boolean allowed = true;
        if (currentUserProvider.isStudent()) {
            allowed = !assignment.isDraft()
                    && enrolledSubjectIds(currentUserProvider.getOwnStudentId()).contains(subjectId);
        } else if (currentUserProvider.isParent()) {
            allowed = !assignment.isDraft() && childrenSubjectIds().contains(subjectId);
        } else if (currentUserProvider.isTeacher()) {
            allowed = isAuthor(assignment)
                    || (!assignment.isDraft() && currentUserProvider.teacherTeachesSubject(subjectId));
        }
        if (!allowed) {
            throw new AccessDeniedException("You do not have access to this assignment");
        }
    }

    /** Administrators, and the teacher who wrote it. */
    public void assertManages(Assignment assignment) {
        if (currentUserProvider.isStudent() || currentUserProvider.isParent()
                || (currentUserProvider.isTeacher() && !isAuthor(assignment))) {
            throw new AccessDeniedException("Only the assignment's teacher or an administrator may do this");
        }
    }

    /**
     * Administrators and the author see every submission. Another teacher of the
     * same subject sees only students from classes assigned to them.
     */
    public boolean canReview(Submission submission) {
        if (currentUserProvider.isStudent() || currentUserProvider.isParent()) {
            return false;
        }
        if (!currentUserProvider.isTeacher()) {
            return true;
        }
        Assignment assignment = submission.getAssignment();
        Long subjectId = assignment.getSubject().getId();
        return isAuthor(assignment) || (currentUserProvider.teacherTeachesSubject(subjectId)
                && currentUserProvider.teacherAssignedTo(subjectId, submission.getStudent().getClassRoom()));
    }

    public void assertCanReview(Submission submission) {
        if (!canReview(submission)) {
            throw new AccessDeniedException("You cannot review this submission");
        }
    }

    public void assertCanViewSubmission(Submission submission) {
        Long studentId = submission.getStudent().getId();
        boolean allowed;
        if (currentUserProvider.isStudent()) {
            allowed = studentId.equals(currentUserProvider.getOwnStudentId());
        } else if (currentUserProvider.isParent()) {
            allowed = currentUserProvider.getOwnStudentIds().contains(studentId);
        } else {
            allowed = canReview(submission);
        }
        if (!allowed) {
            throw new AccessDeniedException("You do not have access to this submission");
        }
    }

    public Set<Long> childrenSubjectIds() {
        return currentUserProvider.getOwnStudentIds().stream()
                .flatMap(studentId -> enrolledSubjectIds(studentId).stream())
                .collect(Collectors.toSet());
    }

    public Set<Long> enrolledSubjectIds(Long studentId) {
        return enrollmentRepository.findByStudent_IdAndStatus(studentId, EnrollmentStatus.ACTIVE).stream()
                .map(enrollment -> enrollment.getSubject().getId())
                .collect(Collectors.toSet());
    }

    private boolean isAuthor(Assignment assignment) {
        return assignment.getTeacher() != null
                && assignment.getTeacher().getId().equals(currentUserProvider.getOwnTeacherId());
    }
}
