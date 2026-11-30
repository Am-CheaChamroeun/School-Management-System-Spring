package school_management_system.com.school_management_system.enrollment;

import school_management_system.com.school_management_system.academicyear.AcademicYearGuard;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.springframework.security.access.AccessDeniedException;
import java.util.Set;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import school_management_system.com.school_management_system.common.response.PageResponse;
import school_management_system.com.school_management_system.common.security.CurrentUserProvider;
import school_management_system.com.school_management_system.student.Student;
import school_management_system.com.school_management_system.student.StudentNotFoundException;
import school_management_system.com.school_management_system.student.StudentRepository;
import school_management_system.com.school_management_system.student.StudentStatus;
import school_management_system.com.school_management_system.subject.Subject;
import school_management_system.com.school_management_system.subject.SubjectNotFoundException;
import school_management_system.com.school_management_system.subject.SubjectRepository;
import school_management_system.com.school_management_system.term.NoCurrentTermException;
import school_management_system.com.school_management_system.term.Term;
import school_management_system.com.school_management_system.term.TermNotFoundException;
import school_management_system.com.school_management_system.term.TermRepository;

@ExtendWith(MockitoExtension.class)
class EnrollmentServiceImplTest {

    @Mock
    private EnrollmentRepository enrollmentRepository;

    @Mock
    private StudentRepository studentRepository;

    @Mock
    private SubjectRepository subjectRepository;

    @Mock
    private TermRepository termRepository;

    @Mock
    private CurrentUserProvider currentUserProvider;

    @Mock
    private AcademicYearGuard academicYearGuard;

    @InjectMocks
    private EnrollmentServiceImpl enrollmentService;

    @Test
    void shouldReturnEnrollmentResponseWhenIdExists() {
        Enrollment enrollment = buildEnrollment();

        when(enrollmentRepository.findById(1L)).thenReturn(Optional.of(enrollment));

        EnrollmentResponse result = enrollmentService.getById(1L);

        assertThat(result.getId()).isEqualTo(1L);
        assertThat(result.getStudent().getFirstName()).isEqualTo("Olivia");
        assertThat(result.getSubject().getName()).isEqualTo("Mathematics");
        assertThat(result.getStatus()).isEqualTo(EnrollmentStatus.ACTIVE);
    }

    @Test
    void shouldThrowWhenIdDoesNotExist() {
        when(enrollmentRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> enrollmentService.getById(999L))
                .isInstanceOf(EnrollmentNotFoundException.class)
                .hasMessageContaining("999");
    }

    @Test
    void shouldAllowStudentToAccessTheirOwnEnrollment() {
        Enrollment enrollment = buildEnrollment();

        when(enrollmentRepository.findById(1L)).thenReturn(Optional.of(enrollment));
        when(currentUserProvider.isStudent()).thenReturn(true);
        when(currentUserProvider.getOwnStudentId()).thenReturn(1L);

        EnrollmentResponse result = enrollmentService.getById(1L);

        assertThat(result.getId()).isEqualTo(1L);
    }

    @Test
    void shouldDenyStudentAccessToAnotherStudentsEnrollment() {
        Enrollment enrollment = buildEnrollment();

        when(enrollmentRepository.findById(1L)).thenReturn(Optional.of(enrollment));
        when(currentUserProvider.isStudent()).thenReturn(true);
        when(currentUserProvider.getOwnStudentId()).thenReturn(2L);

        assertThatThrownBy(() -> enrollmentService.getById(1L))
                .isInstanceOf(org.springframework.security.access.AccessDeniedException.class);
    }

    @Test
    void shouldScopeGetAllToOwnEnrollmentsForStudent() {
        Enrollment enrollment = buildEnrollment();

        Page<Enrollment> page = new PageImpl<>(List.of(enrollment), PageRequest.of(0, 10, Sort.by("id")), 1);
        when(currentUserProvider.isStudent()).thenReturn(true);
        when(currentUserProvider.getOwnStudentId()).thenReturn(1L);
        when(enrollmentRepository.findByStudentId(1L, PageRequest.of(0, 10, Sort.by("id")))).thenReturn(page);

        PageResponse<EnrollmentResponse> result = enrollmentService.getAll(1, 10);

        assertThat(result.getData()).hasSize(1);
        verify(enrollmentRepository, never()).findAll(any(PageRequest.class));
    }

    @Test
    void shouldCreateAndReturnEnrollment() {
        EnrollmentRequest request = new EnrollmentRequest();
        request.setStudentId(1L);
        request.setSubjectId(10L);
        request.setTermId(5L);
        request.setEnrolledDate(LocalDate.of(2026, 9, 1));
        request.setStatus(EnrollmentStatus.ACTIVE);

        Student student = new Student();
        student.setId(1L);
        student.setFirstName("Olivia");
        student.setLastName("Harris");

        Subject subject = new Subject();
        subject.setId(10L);
        subject.setName("Mathematics");

        Term term = new Term();
        term.setId(5L);
        term.setName("Fall 2026");

        when(studentRepository.findById(1L)).thenReturn(Optional.of(student));
        when(subjectRepository.findById(10L)).thenReturn(Optional.of(subject));
        when(termRepository.findById(5L)).thenReturn(Optional.of(term));
        when(enrollmentRepository.save(any(Enrollment.class))).thenAnswer(invocation -> invocation.getArgument(0));

        EnrollmentResponse result = enrollmentService.create(request);

        assertThat(result.getStudent().getId()).isEqualTo(1L);
        assertThat(result.getSubject().getId()).isEqualTo(10L);
        assertThat(result.getTerm().getId()).isEqualTo(5L);
        assertThat(result.getEnrolledDate()).isEqualTo(LocalDate.of(2026, 9, 1));
        assertThat(result.getStatus()).isEqualTo(EnrollmentStatus.ACTIVE);
    }

    @Test
    void shouldThrowWhenCreatingWithNonExistentTerm() {
        EnrollmentRequest request = new EnrollmentRequest();
        request.setStudentId(1L);
        request.setSubjectId(10L);
        request.setTermId(999L);
        request.setEnrolledDate(LocalDate.of(2026, 9, 1));
        request.setStatus(EnrollmentStatus.ACTIVE);

        Student student = new Student();
        student.setId(1L);

        Subject subject = new Subject();
        subject.setId(10L);

        when(studentRepository.findById(1L)).thenReturn(Optional.of(student));
        when(subjectRepository.findById(10L)).thenReturn(Optional.of(subject));
        when(termRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> enrollmentService.create(request))
                .isInstanceOf(TermNotFoundException.class)
                .hasMessageContaining("999");
    }

    @Test
    void shouldThrowWhenCreatingWithNonExistentStudent() {
        EnrollmentRequest request = new EnrollmentRequest();
        request.setStudentId(999L);
        request.setSubjectId(10L);
        request.setEnrolledDate(LocalDate.of(2026, 9, 1));
        request.setStatus(EnrollmentStatus.ACTIVE);

        when(studentRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> enrollmentService.create(request))
                .isInstanceOf(StudentNotFoundException.class)
                .hasMessageContaining("999");
    }

    @Test
    void shouldThrowWhenCreatingWithNonExistentSubject() {
        EnrollmentRequest request = new EnrollmentRequest();
        request.setStudentId(1L);
        request.setSubjectId(999L);
        request.setEnrolledDate(LocalDate.of(2026, 9, 1));
        request.setStatus(EnrollmentStatus.ACTIVE);

        Student student = new Student();
        student.setId(1L);

        when(studentRepository.findById(1L)).thenReturn(Optional.of(student));
        when(subjectRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> enrollmentService.create(request))
                .isInstanceOf(SubjectNotFoundException.class)
                .hasMessageContaining("999");
    }

    @Test
    void shouldSelfEnrollInSubjectForCurrentTerm() {
        SelfEnrollmentRequest request = new SelfEnrollmentRequest();
        request.setSubjectId(10L);

        Student student = new Student();
        student.setId(1L);
        student.setFirstName("Olivia");
        student.setLastName("Harris");

        Subject subject = new Subject();
        subject.setId(10L);
        subject.setName("Mathematics");

        Term currentTerm = new Term();
        currentTerm.setId(5L);
        currentTerm.setCurrent(true);
        currentTerm.setRegistrationOpen(true);

        when(termRepository.findByCurrentTrue()).thenReturn(Optional.of(currentTerm));
        when(currentUserProvider.getOwnStudentId()).thenReturn(1L);
        when(subjectRepository.findById(10L)).thenReturn(Optional.of(subject));
        when(enrollmentRepository.existsByStudent_IdAndSubject_IdAndTerm_Id(1L, 10L, 5L)).thenReturn(false);
        when(studentRepository.findById(1L)).thenReturn(Optional.of(student));
        when(enrollmentRepository.save(any(Enrollment.class))).thenAnswer(invocation -> invocation.getArgument(0));

        EnrollmentResponse result = enrollmentService.selfEnroll(request);

        assertThat(result.getStudent().getId()).isEqualTo(1L);
        assertThat(result.getSubject().getId()).isEqualTo(10L);
        assertThat(result.getTerm().getId()).isEqualTo(5L);
        assertThat(result.getStatus()).isEqualTo(EnrollmentStatus.ACTIVE);
        assertThat(result.getEnrolledDate()).isEqualTo(LocalDate.now());
    }

    @Test
    void shouldThrowWhenSelfEnrollingWithNoCurrentTerm() {
        SelfEnrollmentRequest request = new SelfEnrollmentRequest();
        request.setSubjectId(10L);

        when(termRepository.findByCurrentTrue()).thenReturn(Optional.empty());

        assertThatThrownBy(() -> enrollmentService.selfEnroll(request))
                .isInstanceOf(NoCurrentTermException.class);
    }

    @Test
    void shouldThrowWhenRegistrationIsClosed() {
        SelfEnrollmentRequest request = new SelfEnrollmentRequest();
        request.setSubjectId(10L);

        Term currentTerm = new Term();
        currentTerm.setId(5L);
        currentTerm.setCurrent(true);
        currentTerm.setRegistrationOpen(false);

        when(termRepository.findByCurrentTrue()).thenReturn(Optional.of(currentTerm));

        assertThatThrownBy(() -> enrollmentService.selfEnroll(request))
                .isInstanceOf(RegistrationClosedException.class);
    }

    @Test
    void shouldThrowWhenSelfEnrollingInSameSubjectTwice() {
        SelfEnrollmentRequest request = new SelfEnrollmentRequest();
        request.setSubjectId(10L);

        Subject subject = new Subject();
        subject.setId(10L);

        Term currentTerm = new Term();
        currentTerm.setId(5L);
        currentTerm.setCurrent(true);
        currentTerm.setRegistrationOpen(true);

        when(termRepository.findByCurrentTrue()).thenReturn(Optional.of(currentTerm));
        when(currentUserProvider.getOwnStudentId()).thenReturn(1L);
        when(subjectRepository.findById(10L)).thenReturn(Optional.of(subject));
        when(enrollmentRepository.existsByStudent_IdAndSubject_IdAndTerm_Id(1L, 10L, 5L)).thenReturn(true);

        assertThatThrownBy(() -> enrollmentService.selfEnroll(request))
                .isInstanceOf(AlreadyEnrolledException.class);

        verify(enrollmentRepository, never()).save(any(Enrollment.class));
    }

    @Test
    void shouldReturnPagedEnrollments() {
        Enrollment enrollment = buildEnrollment();

        Page<Enrollment> page = new PageImpl<>(List.of(enrollment), PageRequest.of(0, 10, Sort.by("id")), 1);
        when(enrollmentRepository.findAll(PageRequest.of(0, 10, Sort.by("id")))).thenReturn(page);

        PageResponse<EnrollmentResponse> result = enrollmentService.getAll(1, 10);

        assertThat(result.getData()).hasSize(1);
        assertThat(result.getMetadata().getTotalElements()).isEqualTo(1);
        assertThat(result.getMetadata().getPage()).isEqualTo(1);
    }

    @Test
    void shouldUpdateEnrollmentStatus() {
        Enrollment enrollment = buildEnrollment();

        EnrollmentRequest request = new EnrollmentRequest();
        request.setStudentId(1L);
        request.setSubjectId(10L);
        request.setTermId(5L);
        request.setEnrolledDate(enrollment.getEnrolledDate());
        request.setStatus(EnrollmentStatus.COMPLETED);

        when(enrollmentRepository.findById(1L)).thenReturn(Optional.of(enrollment));
        when(studentRepository.findById(1L)).thenReturn(Optional.of(enrollment.getStudent()));
        when(subjectRepository.findById(10L)).thenReturn(Optional.of(enrollment.getSubject()));
        when(termRepository.findById(5L)).thenReturn(Optional.of(enrollment.getTerm()));
        when(enrollmentRepository.save(any(Enrollment.class))).thenAnswer(invocation -> invocation.getArgument(0));

        EnrollmentResponse result = enrollmentService.update(1L, request);

        assertThat(result.getStatus()).isEqualTo(EnrollmentStatus.COMPLETED);
    }

    @Test
    void shouldDeleteEnrollment() {
        enrollmentService.delete(1L);

        verify(enrollmentRepository).deleteById(1L);
    }

    private Enrollment buildEnrollment() {
        Student student = new Student();
        student.setId(1L);
        student.setFirstName("Olivia");
        student.setLastName("Harris");

        Subject subject = new Subject();
        subject.setId(10L);
        subject.setName("Mathematics");

        Term term = new Term();
        term.setId(5L);
        term.setName("Fall 2026");

        Enrollment enrollment = new Enrollment();
        enrollment.setId(1L);
        enrollment.setStudent(student);
        enrollment.setSubject(subject);
        enrollment.setTerm(term);
        enrollment.setEnrolledDate(LocalDate.of(2026, 9, 1));
        enrollment.setStatus(EnrollmentStatus.ACTIVE);
        return enrollment;
    }

    @Test
    void shouldRejectEnrollingGraduatedStudent() {
        EnrollmentRequest request = new EnrollmentRequest();
        request.setStudentId(1L);
        request.setSubjectId(10L);
        request.setTermId(5L);
        request.setEnrolledDate(LocalDate.of(2026, 9, 1));
        request.setStatus(EnrollmentStatus.ACTIVE);

        Student graduate = new Student();
        graduate.setId(1L);
        graduate.setStatus(StudentStatus.GRADUATED);
        when(studentRepository.findById(1L)).thenReturn(Optional.of(graduate));

        assertThatThrownBy(() -> enrollmentService.create(request))
                .isInstanceOf(StudentNotActiveException.class)
                .hasMessageContaining("GRADUATED");
        verify(enrollmentRepository, never()).save(any());
    }

    @Test
    void shouldRejectSelfEnrollmentByGraduatedStudent() {
        SelfEnrollmentRequest request = new SelfEnrollmentRequest();
        request.setSubjectId(10L);

        Subject subject = new Subject();
        subject.setId(10L);

        Term currentTerm = new Term();
        currentTerm.setId(5L);
        currentTerm.setCurrent(true);
        currentTerm.setRegistrationOpen(true);

        Student graduate = new Student();
        graduate.setId(1L);
        graduate.setStatus(StudentStatus.GRADUATED);

        when(termRepository.findByCurrentTrue()).thenReturn(Optional.of(currentTerm));
        when(currentUserProvider.getOwnStudentId()).thenReturn(1L);
        when(subjectRepository.findById(10L)).thenReturn(Optional.of(subject));
        when(enrollmentRepository.existsByStudent_IdAndSubject_IdAndTerm_Id(1L, 10L, 5L)).thenReturn(false);
        when(studentRepository.findById(1L)).thenReturn(Optional.of(graduate));

        assertThatThrownBy(() -> enrollmentService.selfEnroll(request))
                .isInstanceOf(StudentNotActiveException.class);
        verify(enrollmentRepository, never()).save(any());
    }

    @Test
    void shouldScopeGetAllToOwnChildrensEnrollmentsForParent() {
        Page<Enrollment> page = new PageImpl<>(List.of(buildEnrollment()), PageRequest.of(0, 10, Sort.by("id")), 1);
        when(currentUserProvider.isParent()).thenReturn(true);
        when(currentUserProvider.getOwnStudentIds()).thenReturn(Set.of(1L));
        when(enrollmentRepository.findByStudent_IdIn(Set.of(1L), PageRequest.of(0, 10, Sort.by("id")))).thenReturn(page);

        PageResponse<EnrollmentResponse> result = enrollmentService.getAll(1, 10);

        assertThat(result.getData()).hasSize(1);
        verify(enrollmentRepository, never()).findAll(any(PageRequest.class));
    }

    @Test
    void shouldDenyParentAccessToEnrollmentOfChildThatIsNotTheirs() {
        when(enrollmentRepository.findById(1L)).thenReturn(Optional.of(buildEnrollment()));
        when(currentUserProvider.isParent()).thenReturn(true);
        when(currentUserProvider.getOwnStudentIds()).thenReturn(Set.of(2L));

        assertThatThrownBy(() -> enrollmentService.getById(1L))
                .isInstanceOf(AccessDeniedException.class);
    }
}
