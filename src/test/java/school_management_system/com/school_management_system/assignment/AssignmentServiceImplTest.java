package school_management_system.com.school_management_system.assignment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import school_management_system.com.school_management_system.common.response.PageResponse;
import school_management_system.com.school_management_system.common.security.CurrentUserProvider;
import school_management_system.com.school_management_system.enrollment.Enrollment;
import school_management_system.com.school_management_system.enrollment.EnrollmentRepository;
import school_management_system.com.school_management_system.enrollment.EnrollmentStatus;
import school_management_system.com.school_management_system.subject.Subject;
import school_management_system.com.school_management_system.subject.SubjectRepository;
import school_management_system.com.school_management_system.teacher.Teacher;
import school_management_system.com.school_management_system.teacher.TeacherRepository;

@ExtendWith(MockitoExtension.class)
class AssignmentServiceImplTest {

    @Mock
    private AssignmentRepository assignmentRepository;

    @Mock
    private SubjectRepository subjectRepository;

    @Mock
    private TeacherRepository teacherRepository;

    @Mock
    private EnrollmentRepository enrollmentRepository;

    @Mock
    private CurrentUserProvider currentUserProvider;

    @InjectMocks
    private AssignmentServiceImpl assignmentService;

    private Subject buildSubject() {
        Subject subject = new Subject();
        subject.setId(10L);
        subject.setName("Mathematics");
        return subject;
    }

    private Teacher buildTeacher(Set<Subject> subjects) {
        Teacher teacher = new Teacher();
        teacher.setId(20L);
        teacher.setFirstName("Jane");
        teacher.setLastName("Smith");
        teacher.setSubjects(subjects);
        return teacher;
    }

    @Test
    void shouldCreateAssignmentWhenTeacherTeachesSubject() {
        Subject subject = buildSubject();
        Teacher teacher = buildTeacher(Set.of(subject));

        AssignmentRequest request = new AssignmentRequest();
        request.setSubjectId(10L);
        request.setTeacherId(20L);
        request.setTitle("Homework 1");
        request.setDescription("Chapter 1 exercises");
        request.setDueDate(LocalDate.of(2026, 10, 30));

        when(subjectRepository.findById(10L)).thenReturn(Optional.of(subject));
        when(teacherRepository.findById(20L)).thenReturn(Optional.of(teacher));
        when(teacherRepository.existsByIdAndSubjects_Id(20L, 10L)).thenReturn(true);
        when(assignmentRepository.save(any(Assignment.class))).thenAnswer(invocation -> invocation.getArgument(0));

        AssignmentResponse result = assignmentService.create(request);

        assertThat(result.getTitle()).isEqualTo("Homework 1");
        assertThat(result.getSubject().getId()).isEqualTo(10L);
        assertThat(result.getTeacher().getId()).isEqualTo(20L);
        assertThat(result.getDueDate()).isEqualTo(LocalDate.of(2026, 10, 30));
    }

    @Test
    void shouldThrowWhenTeacherDoesNotTeachSubject() {
        Subject subject = buildSubject();
        Teacher teacher = buildTeacher(Set.of());

        AssignmentRequest request = new AssignmentRequest();
        request.setSubjectId(10L);
        request.setTeacherId(20L);
        request.setTitle("Homework 1");
        request.setDueDate(LocalDate.of(2026, 10, 30));

        when(subjectRepository.findById(10L)).thenReturn(Optional.of(subject));
        when(teacherRepository.findById(20L)).thenReturn(Optional.of(teacher));
        when(teacherRepository.existsByIdAndSubjects_Id(20L, 10L)).thenReturn(false);

        assertThatThrownBy(() -> assignmentService.create(request))
                .isInstanceOf(AssignmentTeacherNotQualifiedException.class);

        verify(assignmentRepository, never()).save(any(Assignment.class));
    }

    @Test
    void shouldDenyTeacherCreatingAssignmentForAnotherTeacher() {
        Subject subject = buildSubject();
        Teacher teacher = buildTeacher(Set.of(subject));

        AssignmentRequest request = new AssignmentRequest();
        request.setSubjectId(10L);
        request.setTeacherId(20L);
        request.setTitle("Homework 1");
        request.setDueDate(LocalDate.of(2026, 10, 30));

        when(subjectRepository.findById(10L)).thenReturn(Optional.of(subject));
        when(teacherRepository.findById(20L)).thenReturn(Optional.of(teacher));
        when(currentUserProvider.isTeacher()).thenReturn(true);
        when(currentUserProvider.getOwnTeacherId()).thenReturn(99L);

        assertThatThrownBy(() -> assignmentService.create(request))
                .isInstanceOf(org.springframework.security.access.AccessDeniedException.class);

        verify(assignmentRepository, never()).save(any(Assignment.class));
    }

    @Test
    void shouldThrowWhenIdDoesNotExist() {
        when(assignmentRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> assignmentService.getById(999L))
                .isInstanceOf(AssignmentNotFoundException.class)
                .hasMessageContaining("999");
    }

    @Test
    void shouldScopeGetAllToEnrolledSubjectsForStudent() {
        Subject subject = buildSubject();
        Enrollment enrollment = new Enrollment();
        enrollment.setSubject(subject);

        Assignment assignment = new Assignment();
        assignment.setId(1L);
        assignment.setSubject(subject);
        assignment.setTeacher(buildTeacher(Set.of(subject)));
        assignment.setTitle("Homework 1");
        assignment.setDueDate(LocalDate.of(2026, 10, 30));

        Page<Assignment> page = new PageImpl<>(List.of(assignment), PageRequest.of(0, 10), 1);

        when(currentUserProvider.isStudent()).thenReturn(true);
        when(currentUserProvider.getOwnStudentId()).thenReturn(1L);
        when(enrollmentRepository.findByStudent_IdAndStatus(1L, EnrollmentStatus.ACTIVE)).thenReturn(List.of(enrollment));
        when(assignmentRepository.findBySubject_IdIn(eq(Set.of(10L)), any(PageRequest.class))).thenReturn(page);

        PageResponse<AssignmentResponse> result = assignmentService.getAll(1, 10);

        assertThat(result.getData()).hasSize(1);
    }

    @Test
    void shouldReturnEmptyPageWhenStudentHasNoActiveEnrollments() {
        when(currentUserProvider.isStudent()).thenReturn(true);
        when(currentUserProvider.getOwnStudentId()).thenReturn(1L);
        when(enrollmentRepository.findByStudent_IdAndStatus(1L, EnrollmentStatus.ACTIVE)).thenReturn(List.of());

        PageResponse<AssignmentResponse> result = assignmentService.getAll(1, 10);

        assertThat(result.getData()).isEmpty();
        verify(assignmentRepository, never()).findBySubject_IdIn(any(), any());
    }

    @Test
    void shouldReturnAllAssignmentsForAdmin() {
        Assignment assignment = new Assignment();
        assignment.setId(1L);
        assignment.setSubject(buildSubject());
        assignment.setTeacher(buildTeacher(Set.of()));
        assignment.setTitle("Homework 1");
        assignment.setDueDate(LocalDate.of(2026, 10, 30));

        Page<Assignment> page = new PageImpl<>(List.of(assignment), PageRequest.of(0, 10), 1);
        when(assignmentRepository.findAll(PageRequest.of(0, 10))).thenReturn(page);

        PageResponse<AssignmentResponse> result = assignmentService.getAll(1, 10);

        assertThat(result.getData()).hasSize(1);
    }

    @Test
    void shouldDeleteAssignment() {
        assignmentService.delete(1L);

        verify(assignmentRepository).deleteById(1L);
    }
}
