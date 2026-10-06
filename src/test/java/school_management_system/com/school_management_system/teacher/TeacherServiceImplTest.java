package school_management_system.com.school_management_system.teacher;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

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
import school_management_system.com.school_management_system.subject.Subject;
import school_management_system.com.school_management_system.subject.SubjectNotFoundException;
import school_management_system.com.school_management_system.subject.SubjectRepository;

@ExtendWith(MockitoExtension.class)
class TeacherServiceImplTest {

    @Mock
    private TeacherRepository teacherRepository;

    @Mock
    private SubjectRepository subjectRepository;

    @InjectMocks
    private TeacherServiceImpl teacherService;

    @Test
    void shouldReturnTeacherResponseWhenIdExists() {
        Teacher teacher = new Teacher();
        teacher.setId(1L);
        teacher.setFirstName("John");
        teacher.setLastName("Doe");
        teacher.setEmail("john.doe@school.com");

        when(teacherRepository.findById(1L)).thenReturn(Optional.of(teacher));

        TeacherResponse result = teacherService.getById(1L);

        assertThat(result.getId()).isEqualTo(1L);
        assertThat(result.getFirstName()).isEqualTo("John");
        assertThat(result.getEmail()).isEqualTo("john.doe@school.com");
    }

    @Test
    void shouldThrowWhenIdDoesNotExist() {
        when(teacherRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> teacherService.getById(999L))
                .isInstanceOf(TeacherNotFoundException.class)
                .hasMessageContaining("999");
    }

    @Test
    void shouldCreateAndReturnTeacher() {
        TeacherRequest request = new TeacherRequest();
        request.setFirstName("Jane");
        request.setLastName("Smith");
        request.setEmail("jane.smith@school.com");

        Teacher saved = new Teacher();
        saved.setId(5L);
        saved.setFirstName("Jane");
        saved.setLastName("Smith");
        saved.setEmail("jane.smith@school.com");

        when(teacherRepository.save(org.mockito.ArgumentMatchers.any(Teacher.class))).thenReturn(saved);

        TeacherResponse result = teacherService.create(request);

        assertThat(result.getId()).isEqualTo(5L);
        assertThat(result.getFirstName()).isEqualTo("Jane");
    }

    @Test
    void shouldReturnPagedTeachers() {
        Teacher teacher = new Teacher();
        teacher.setId(1L);
        teacher.setFirstName("John");
        teacher.setLastName("Doe");
        teacher.setEmail("john.doe@school.com");

        Page<Teacher> page = new PageImpl<>(java.util.List.of(teacher), PageRequest.of(0, 10), 1);
        when(teacherRepository.findAll(PageRequest.of(0, 10))).thenReturn(page);

        PageResponse<TeacherResponse> result = teacherService.getAll(1, 10);

        assertThat(result.getData()).hasSize(1);
        assertThat(result.getMetadata().getTotalElements()).isEqualTo(1);
        assertThat(result.getMetadata().getPage()).isEqualTo(1);
    }

    @Test
    void shouldDeleteTeacher() {
        teacherService.delete(1L);

        verify(teacherRepository).deleteById(1L);
    }

    @Test
    void shouldAssignSubjectsToTeacher() {
        Teacher teacher = new Teacher();
        teacher.setId(1L);
        teacher.setFirstName("John");
        teacher.setLastName("Doe");
        teacher.setEmail("john.doe@school.com");

        Subject math = new Subject();
        math.setId(10L);
        math.setName("Mathematics");

        when(teacherRepository.findById(1L)).thenReturn(Optional.of(teacher));
        when(subjectRepository.findById(10L)).thenReturn(Optional.of(math));
        when(teacherRepository.save(org.mockito.ArgumentMatchers.any(Teacher.class))).thenAnswer(invocation -> invocation.getArgument(0));

        TeacherResponse result = teacherService.assignSubjects(1L, List.of(10L));

        assertThat(result.getSubjects()).hasSize(1);
        assertThat(result.getSubjects().get(0).getName()).isEqualTo("Mathematics");
        assertThat(teacher.getSubjects()).isEqualTo(Set.of(math));
    }

    @Test
    void shouldThrowWhenAssigningNonExistentSubject() {
        Teacher teacher = new Teacher();
        teacher.setId(1L);

        when(teacherRepository.findById(1L)).thenReturn(Optional.of(teacher));
        when(subjectRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> teacherService.assignSubjects(1L, List.of(999L)))
                .isInstanceOf(SubjectNotFoundException.class)
                .hasMessageContaining("999");
    }
}
