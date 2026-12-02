package school_management_system.com.school_management_system.assignment;

import school_management_system.com.school_management_system.enrollment.EnrollmentRepository;
import school_management_system.com.school_management_system.enrollment.EnrollmentStatus;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import school_management_system.com.school_management_system.common.security.CurrentUserProvider;
import school_management_system.com.school_management_system.student.Student;
import school_management_system.com.school_management_system.student.StudentRepository;
import school_management_system.com.school_management_system.subject.Subject;

@ExtendWith(MockitoExtension.class)
class SubmissionServiceImplTest {

    @Mock
    private SubmissionRepository submissionRepository;

    @Mock
    private AssignmentRepository assignmentRepository;

    @Mock
    private StudentRepository studentRepository;

    @Mock
    private CurrentUserProvider currentUserProvider;

    @Mock
    private EnrollmentRepository enrollmentRepository;

    @Mock
    private SubmissionAttemptRepository attemptRepository;

    private SubmissionServiceImpl submissionService;

    @BeforeEach
    void createService() {
        submissionService = new SubmissionServiceImpl(submissionRepository, assignmentRepository,
                studentRepository, currentUserProvider, enrollmentRepository,
                new AssignmentAccess(currentUserProvider, enrollmentRepository), attemptRepository,
                new SubmissionResponses(), Clock.systemDefaultZone());
    }

    private Assignment buildAssignment(Long id, LocalDate dueDate) {
        Subject subject = new Subject();
        subject.setId(10L);
        subject.setName("Mathematics");

        Assignment assignment = new Assignment();
        assignment.setId(id);
        assignment.setSubject(subject);
        assignment.setDueDate(dueDate);
        return assignment;
    }

    @Test
    void shouldMarkSubmissionOnTimeWhenBeforeDueDate() {
        Assignment assignment = buildAssignment(1L, LocalDate.now().plusDays(1));

        Student student = new Student();
        student.setId(5L);
        student.setFirstName("Olivia");
        student.setLastName("Harris");

        SubmissionRequest request = new SubmissionRequest();
        request.setContent("My answer");

        when(assignmentRepository.findById(1L)).thenReturn(Optional.of(assignment));
        when(currentUserProvider.getOwnStudentId()).thenReturn(5L);
        when(enrollmentRepository.existsByStudent_IdAndSubject_IdAndStatus(5L, 10L, EnrollmentStatus.ACTIVE))
                .thenReturn(true);
        when(submissionRepository.findForUpdate(1L, 5L)).thenReturn(Optional.empty());
        when(studentRepository.findById(5L)).thenReturn(Optional.of(student));
        when(submissionRepository.save(any(Submission.class))).thenAnswer(invocation -> invocation.getArgument(0));

        SubmissionResponse result = submissionService.submit(1L, request);

        assertThat(result.getStatus()).isEqualTo(SubmissionStatus.ON_TIME);
        assertThat(result.getContent()).isEqualTo("My answer");
        assertThat(result.getStudent().getId()).isEqualTo(5L);
    }

    @Test
    void shouldMarkSubmissionLateWhenAfterDueDate() {
        Assignment assignment = buildAssignment(1L, LocalDate.now().minusDays(1));

        Student student = new Student();
        student.setId(5L);

        SubmissionRequest request = new SubmissionRequest();
        request.setContent("Late answer");

        when(assignmentRepository.findById(1L)).thenReturn(Optional.of(assignment));
        when(currentUserProvider.getOwnStudentId()).thenReturn(5L);
        when(enrollmentRepository.existsByStudent_IdAndSubject_IdAndStatus(5L, 10L, EnrollmentStatus.ACTIVE))
                .thenReturn(true);
        when(submissionRepository.findForUpdate(1L, 5L)).thenReturn(Optional.empty());
        when(studentRepository.findById(5L)).thenReturn(Optional.of(student));
        when(submissionRepository.save(any(Submission.class))).thenAnswer(invocation -> invocation.getArgument(0));

        SubmissionResponse result = submissionService.submit(1L, request);

        assertThat(result.getStatus()).isEqualTo(SubmissionStatus.LATE);
    }

    @Test
    void shouldThrowWhenSubmittingTwice() {
        Assignment assignment = buildAssignment(1L, LocalDate.now().plusDays(1));

        SubmissionRequest request = new SubmissionRequest();
        request.setContent("My answer");

        when(assignmentRepository.findById(1L)).thenReturn(Optional.of(assignment));
        when(currentUserProvider.getOwnStudentId()).thenReturn(5L);
        when(enrollmentRepository.existsByStudent_IdAndSubject_IdAndStatus(5L, 10L, EnrollmentStatus.ACTIVE))
                .thenReturn(true);
        when(submissionRepository.findForUpdate(1L, 5L)).thenReturn(Optional.of(new Submission()));

        assertThatThrownBy(() -> submissionService.submit(1L, request))
                .isInstanceOf(AlreadySubmittedException.class);

        verify(submissionRepository, never()).save(any(Submission.class));
    }

    @Test
    void shouldThrowWhenAssignmentDoesNotExist() {
        when(assignmentRepository.findById(999L)).thenReturn(Optional.empty());

        SubmissionRequest request = new SubmissionRequest();
        request.setContent("My answer");

        assertThatThrownBy(() -> submissionService.submit(999L, request))
                .isInstanceOf(AssignmentNotFoundException.class)
                .hasMessageContaining("999");
    }

    @Test
    void shouldReturnSubmissionsForTeacherWhoTeachesTheSubject() {
        Assignment assignment = buildAssignment(1L, LocalDate.now().plusDays(1));

        Student student = new Student();
        student.setId(5L);
        student.setFirstName("Olivia");
        student.setLastName("Harris");

        Submission submission = new Submission();
        submission.setId(100L);
        submission.setAssignment(assignment);
        submission.setStudent(student);
        submission.setContent("Answer");
        submission.setStatus(SubmissionStatus.ON_TIME);

        when(assignmentRepository.findById(1L)).thenReturn(Optional.of(assignment));
        when(currentUserProvider.isTeacher()).thenReturn(true);
        when(currentUserProvider.teacherTeachesSubject(10L)).thenReturn(true);
        when(currentUserProvider.teacherAssignedTo(10L, null)).thenReturn(true);
        when(submissionRepository.findByAssignment_Id(1L)).thenReturn(List.of(submission));

        List<SubmissionResponse> result = submissionService.getForAssignment(1L);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getStudent().getFirstName()).isEqualTo("Olivia");
    }

    @Test
    void shouldDenyTeacherViewingSubmissionsForSubjectTheyDoNotTeach() {
        Assignment assignment = buildAssignment(1L, LocalDate.now().plusDays(1));

        when(assignmentRepository.findById(1L)).thenReturn(Optional.of(assignment));
        when(currentUserProvider.isTeacher()).thenReturn(true);
        when(currentUserProvider.teacherTeachesSubject(10L)).thenReturn(false);

        assertThatThrownBy(() -> submissionService.getForAssignment(1L))
                .isInstanceOf(org.springframework.security.access.AccessDeniedException.class);
    }

    // ---- Audit H2 ----

    @Test
    void shouldRejectSubmissionFromAStudentNotEnrolledInTheSubject() {
        Assignment assignment = buildAssignment(1L, LocalDate.now().plusDays(1));
        SubmissionRequest request = new SubmissionRequest();
        request.setContent("My answer");

        when(assignmentRepository.findById(1L)).thenReturn(Optional.of(assignment));
        when(currentUserProvider.getOwnStudentId()).thenReturn(5L);
        when(enrollmentRepository.existsByStudent_IdAndSubject_IdAndStatus(5L, 10L, EnrollmentStatus.ACTIVE))
                .thenReturn(false);

        assertThatThrownBy(() -> submissionService.submit(1L, request))
                .isInstanceOf(org.springframework.security.access.AccessDeniedException.class);
        verify(submissionRepository, never()).save(any(Submission.class));
    }
}
