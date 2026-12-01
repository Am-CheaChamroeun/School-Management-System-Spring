package school_management_system.com.school_management_system.assignment;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import school_management_system.com.school_management_system.common.response.PageResponse;
import school_management_system.com.school_management_system.common.response.Paging;
import school_management_system.com.school_management_system.common.security.CurrentUserProvider;
import school_management_system.com.school_management_system.enrollment.StudentSummary;
import school_management_system.com.school_management_system.student.ClassRoomSummary;
import school_management_system.com.school_management_system.student.Student;
import school_management_system.com.school_management_system.student.StudentNotFoundException;
import school_management_system.com.school_management_system.student.StudentRepository;
import school_management_system.com.school_management_system.teacher.SubjectSummary;

@Service
public class AssignmentProgressServiceImpl implements AssignmentProgressService {

    private static final Sort LATEST_DEADLINE_FIRST =
            Sort.by(Sort.Order.desc("dueDate"), Sort.Order.desc("id"));

    private final AssignmentRepository assignmentRepository;
    private final SubmissionRepository submissionRepository;
    private final StudentRepository studentRepository;
    private final CurrentUserProvider currentUserProvider;
    private final AssignmentAccess access;
    private final Clock clock;

    public AssignmentProgressServiceImpl(
            AssignmentRepository assignmentRepository,
            SubmissionRepository submissionRepository,
            StudentRepository studentRepository,
            CurrentUserProvider currentUserProvider,
            AssignmentAccess access,
            Clock clock) {
        this.assignmentRepository = assignmentRepository;
        this.submissionRepository = submissionRepository;
        this.studentRepository = studentRepository;
        this.currentUserProvider = currentUserProvider;
        this.access = access;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<StudentAssignmentResponse> getForStudent(Long studentId, int page, int size) {
        // Checked before the lookup, so ids cannot be probed.
        boolean own = !currentUserProvider.isStudent() || studentId.equals(currentUserProvider.getOwnStudentId());
        boolean child = !currentUserProvider.isParent() || currentUserProvider.getOwnStudentIds().contains(studentId);
        if (!own || !child) {
            throw new AccessDeniedException("You can only see your own or your children's assignments");
        }
        if (!studentRepository.existsById(studentId)) {
            throw new StudentNotFoundException(studentId);
        }

        Page<Assignment> assignments = assignmentRepository.findBySubject_IdInAndStatus(
                access.enrolledSubjectIds(studentId), AssignmentStatus.PUBLISHED,
                Paging.of(page, size, LATEST_DEADLINE_FIRST));
        Map<Long, Submission> submissions = assignments.isEmpty() ? Map.of() : submissionRepository
                .findByStudent_IdAndAssignment_IdIn(studentId, assignments.map(Assignment::getId).getContent())
                .stream()
                .collect(Collectors.toMap(s -> s.getAssignment().getId(), Function.identity()));
        LocalDate today = LocalDate.now(clock);
        return PageResponse.from(assignments.map(a -> progress(a, submissions.get(a.getId()), today)));
    }

    @Override
    @Transactional(readOnly = true)
    public List<MissingSubmissionResponse> getMissing(Long assignmentId) {
        Assignment assignment = assignmentRepository.findById(assignmentId)
                .orElseThrow(() -> new AssignmentNotFoundException(assignmentId));
        Long subjectId = assignment.getSubject().getId();
        if (assignment.isDraft()) {
            access.assertManages(assignment);
        } else {
            access.assertCanView(assignment);
        }
        boolean author = currentUserProvider.isTeacher() && assignment.getTeacher() != null
                && assignment.getTeacher().getId().equals(currentUserProvider.getOwnTeacherId());
        boolean seesAll = !currentUserProvider.isTeacher() || author;
        boolean overdue = LocalDate.now(clock).isAfter(assignment.getDueDate());

        // A student can hold an enrollment in the subject for more than one term.
        Map<Long, Student> students = new LinkedHashMap<>();
        submissionRepository.findStudentsWithoutSubmission(assignmentId, subjectId)
                .forEach(student -> students.put(student.getId(), student));
        return students.values().stream()
                .filter(student -> seesAll
                        || currentUserProvider.teacherAssignedTo(subjectId, student.getClassRoom()))
                .sorted(Comparator.comparing(Student::getLastName, String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(Student::getId))
                .map(student -> new MissingSubmissionResponse(
                        new StudentSummary(student.getId(), student.getFirstName(), student.getLastName()),
                        student.getClassRoom() == null ? null : new ClassRoomSummary(
                                student.getClassRoom().getId(), student.getClassRoom().getName()),
                        overdue))
                .toList();
    }

    private StudentAssignmentResponse progress(Assignment assignment, Submission submission, LocalDate today) {
        LocalDate deadline = submission == null ? assignment.getDueDate() : submission.deadline();
        ProgressState state;
        if (submission == null) {
            state = today.isAfter(deadline) ? ProgressState.OVERDUE : ProgressState.NOT_SUBMITTED;
        } else if (submission.getReviewState() == ReviewState.GRADED) {
            state = ProgressState.GRADED;
        } else if (submission.getReviewState() == ReviewState.RETURNED) {
            state = ProgressState.RETURNED;
        } else {
            state = submission.getStatus() == SubmissionStatus.LATE ? ProgressState.LATE : ProgressState.SUBMITTED;
        }
        return new StudentAssignmentResponse(assignment.getId(), assignment.getTitle(),
                new SubjectSummary(assignment.getSubject().getId(), assignment.getSubject().getName()),
                deadline, assignment.getMaxScore(), state,
                submission == null ? null : submission.getId(),
                submission == null ? null : submission.getSubmittedAt(),
                submission == null ? null : submission.getScore());
    }
}
