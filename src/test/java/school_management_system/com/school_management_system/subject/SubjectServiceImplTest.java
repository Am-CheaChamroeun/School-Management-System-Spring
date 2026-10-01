package school_management_system.com.school_management_system.subject;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import school_management_system.com.school_management_system.common.response.PageResponse;

@ExtendWith(MockitoExtension.class)
class SubjectServiceImplTest {
    @Mock
    private SubjectRepository subjectRepository;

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

        Page<Subject> page = new PageImpl<>(java.util.List.of(subject), PageRequest.of(0, 10), 1);
        when(subjectRepository.findAll(PageRequest.of(0, 10))).thenReturn(page);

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


}
