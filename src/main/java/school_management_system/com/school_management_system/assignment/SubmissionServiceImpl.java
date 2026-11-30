package school_management_system.com.school_management_system.assignment;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import school_management_system.com.school_management_system.common.security.CurrentUserProvider;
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

    public SubmissionServiceImpl(
            SubmissionRepository submissionRepository,
            AssignmentRepository assignmentRepository,
            StudentRepository studentRepository,
            CurrentUserProvider currentUserProvider) {
        this.submissionRepository = submissionRepository;
        this.assignmentRepository = assignmentRepository;
        this.studentRepository = studentRepository;
        this.currentUserProvider = currentUserProvider;
    }

    @Override
    public SubmissionResponse submit(Long assignmentId, SubmissionRequest request) {
        Assignment assignment = findAssignment(assignmentId);
        Long studentId = currentUserProvider.getOwnStudentId();

        if (submissionRepository.existsByAssignment_IdAndStudent_Id(assignmentId, studentId)) {
            throw new AlreadySubmittedException(assignmentId);
        }

        Student student = findStudent(studentId);
        LocalDateTime now = LocalDateTime.now();

        Submission submission = new Submission();
        submission.setAssignment(assignment);
        submission.setStudent(student);
        submission.setContent(request.getContent());
        submission.setSubmittedAt(now);
        submission.setStatus(now.toLocalDate().isAfter(assignment.getDueDate())
                ? SubmissionStatus.LATE
                : SubmissionStatus.ON_TIME);

        Submission saved = submissionRepository.save(submission);
        return toResponse(saved);
    }

    @Override
    public List<SubmissionResponse> getForAssignment(Long assignmentId) {
        Assignment assignment = findAssignment(assignmentId);

        if (currentUserProvider.isTeacher()
                && !currentUserProvider.teacherTeachesSubject(assignment.getSubject().getId())) {
            throw new AccessDeniedException("Teachers can only view submissions for subjects they teach");
        }

        return submissionRepository.findByAssignment_Id(assignmentId).stream()
                .map(this::toResponse)
                .toList();
    }

    //   ========================= Private Helper Methods ========================

    private Assignment findAssignment(Long id) {
        return assignmentRepository.findById(id)
                .orElseThrow(() -> new AssignmentNotFoundException(id));
    }

    private Student findStudent(Long studentId) {
        return studentRepository.findById(studentId)
                .orElseThrow(() -> new StudentNotFoundException(studentId));
    }

    private SubmissionResponse toResponse(Submission submission) {
        SubmissionResponse response = new SubmissionResponse();
        response.setId(submission.getId());
        response.setAssignmentId(submission.getAssignment().getId());

        Student student = submission.getStudent();
        response.setStudent(new StudentSummary(student.getId(), student.getFirstName(), student.getLastName()));

        response.setContent(submission.getContent());
        response.setSubmittedAt(submission.getSubmittedAt());
        response.setStatus(submission.getStatus());
        return response;
    }
}
