package school_management_system.com.school_management_system.subject;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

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
import school_management_system.com.school_management_system.enrollment.Enrollment;
import school_management_system.com.school_management_system.enrollment.EnrollmentRepository;
import school_management_system.com.school_management_system.term.NoCurrentTermException;
import school_management_system.com.school_management_system.term.Term;
import school_management_system.com.school_management_system.term.TermRepository;

@ExtendWith(MockitoExtension.class)
class SubjectServiceImplTest {
    @Mock
    private SubjectRepository subjectRepository;

    @Mock
    private EnrollmentRepository enrollmentRepository;

    @Mock
    private TermRepository termRepository;

    @Mock
    private CurrentUserProvider currentUserProvider;

    @InjectMocks
    private SubjectServiceImpl subjectService;

    @Test
    void shouldReturnSubjectResponseWhenIdExists() {
        Subject subject = new Subject();
        subject.setId(1L);
        subject.setName("Mathematics");
        subject.setCode("MATH101");
        subject.setCredits(3);

        when(subjectRepository.findById(1L)).thenReturn(Optional.of(subject));

        SubjectResponse result = subjectService.getById(1L);

        assertThat(result.getId()).isEqualTo(1L);
        assertThat(result.getName()).isEqualTo("Mathematics");
        assertThat(result.getCode()).isEqualTo("MATH101");
    }

    @Test
    void shouldThrowWhenIdDoesNotExist() {
        when(subjectRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> subjectService.getById(999L))
                .isInstanceOf(SubjectNotFoundException.class)
                .hasMessageContaining("999");
    }

    @Test
    void shouldCreateAndReturnSubject() {
        SubjectRequest request = new SubjectRequest();
        request.setName("Physics");
        request.setCode("PHYS101");
        request.setCredits(4);

        Subject saved = new Subject();
        saved.setId(5L);
        saved.setName("Physics");
        saved.setCode("PHYS101");
        saved.setCredits(4);

        when(subjectRepository.save(org.mockito.ArgumentMatchers.any(Subject.class))).thenReturn(saved);

        SubjectResponse result = subjectService.create(request);

        assertThat(result.getId()).isEqualTo(5L);
        assertThat(result.getName()).isEqualTo("Physics");
    }

    @Test
    void shouldReturnPagedSubjects() {
        Subject subject = new Subject();
        subject.setId(1L);
        subject.setName("Mathematics");
        subject.setCode("MATH101");
        subject.setCredits(3);

        Page<Subject> page = new PageImpl<>(java.util.List.of(subject), PageRequest.of(0, 10, Sort.by("id")), 1);
        when(subjectRepository.findAll(PageRequest.of(0, 10, Sort.by("id")))).thenReturn(page);

        PageResponse<SubjectResponse> result = subjectService.getAll(1, 10);

        assertThat(result.getData()).hasSize(1);
        assertThat(result.getMetadata().getTotalElements()).isEqualTo(1);
        assertThat(result.getMetadata().getPage()).isEqualTo(1);
    }

    @Test
    void shouldDeleteSubject() {
        subjectService.delete(1L);

        verify(subjectRepository).deleteById(1L);
    }

    @Test
    void shouldExcludeSubjectsTheStudentIsAlreadyEnrolledInForCurrentTerm() {
        Subject math = new Subject();
        math.setId(1L);
        math.setName("Mathematics");

        Subject science = new Subject();
        science.setId(2L);
        science.setName("Science");

        Term currentTerm = new Term();
        currentTerm.setId(5L);
        currentTerm.setCurrent(true);

        Enrollment existingEnrollment = new Enrollment();
        existingEnrollment.setSubject(math);

        when(termRepository.findByCurrentTrue()).thenReturn(Optional.of(currentTerm));
        when(currentUserProvider.getOwnStudentId()).thenReturn(10L);
        when(enrollmentRepository.findByStudent_IdAndTerm_Id(10L, 5L)).thenReturn(List.of(existingEnrollment));
        when(subjectRepository.findAll()).thenReturn(List.of(math, science));

        List<SubjectResponse> result = subjectService.getAvailableForCurrentStudent();

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getId()).isEqualTo(2L);
    }

    @Test
    void shouldThrowWhenCheckingAvailabilityWithNoCurrentTerm() {
        when(termRepository.findByCurrentTrue()).thenReturn(Optional.empty());

        assertThatThrownBy(() -> subjectService.getAvailableForCurrentStudent())
                .isInstanceOf(NoCurrentTermException.class);
    }
}
