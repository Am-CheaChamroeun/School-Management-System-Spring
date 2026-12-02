package school_management_system.com.school_management_system.guardian;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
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
import org.springframework.data.domain.Sort;

import school_management_system.com.school_management_system.common.security.CurrentUserProvider;
import school_management_system.com.school_management_system.common.response.PageResponse;
import school_management_system.com.school_management_system.student.Student;
import school_management_system.com.school_management_system.student.StudentNotFoundException;
import school_management_system.com.school_management_system.student.StudentRepository;

@ExtendWith(MockitoExtension.class)
class GuardianServiceImplTest {

    @Mock
    private GuardianRepository guardianRepository;

    @Mock
    private StudentRepository studentRepository;

    @Mock
    private CurrentUserProvider currentUserProvider;

    @InjectMocks
    private GuardianServiceImpl guardianService;

    @Test
    void shouldCreateAndReturnGuardian() {
        GuardianRequest request = new GuardianRequest();
        request.setFirstName("Mark");
        request.setLastName("Harris");
        request.setEmail("mark.harris@parent.school.edu");

        when(guardianRepository.save(any(Guardian.class))).thenAnswer(invocation -> invocation.getArgument(0));

        GuardianResponse result = guardianService.create(request);

        assertThat(result.getFirstName()).isEqualTo("Mark");
        assertThat(result.getEmail()).isEqualTo("mark.harris@parent.school.edu");
        assertThat(result.getStudents()).isEmpty();
    }

    @Test
    void shouldThrowWhenIdDoesNotExist() {
        when(guardianRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> guardianService.getById(999L))
                .isInstanceOf(GuardianNotFoundException.class)
                .hasMessageContaining("999");
    }

    @Test
    void shouldReturnPagedGuardians() {
        Guardian guardian = new Guardian();
        guardian.setId(1L);
        guardian.setFirstName("Mark");
        guardian.setLastName("Harris");

        Page<Guardian> page = new PageImpl<>(List.of(guardian), PageRequest.of(0, 10, Sort.by("id")), 1);
        when(guardianRepository.findAll(PageRequest.of(0, 10, Sort.by("id")))).thenReturn(page);

        PageResponse<GuardianResponse> result = guardianService.getAll(1, 10);

        assertThat(result.getData()).hasSize(1);
    }

    @Test
    void shouldAssignStudentsToGuardian() {
        Guardian guardian = new Guardian();
        guardian.setId(1L);

        Student student = new Student();
        student.setId(5L);
        student.setFirstName("Olivia");
        student.setLastName("Harris");

        when(guardianRepository.findById(1L)).thenReturn(Optional.of(guardian));
        when(studentRepository.findById(5L)).thenReturn(Optional.of(student));
        when(guardianRepository.save(any(Guardian.class))).thenAnswer(invocation -> invocation.getArgument(0));

        GuardianResponse result = guardianService.assignStudents(1L, List.of(5L));

        assertThat(result.getStudents()).hasSize(1);
        assertThat(result.getStudents().get(0).getFirstName()).isEqualTo("Olivia");
        assertThat(guardian.getStudents()).isEqualTo(Set.of(student));
    }

    @Test
    void shouldThrowWhenAssigningNonExistentStudent() {
        Guardian guardian = new Guardian();
        guardian.setId(1L);

        when(guardianRepository.findById(1L)).thenReturn(Optional.of(guardian));
        when(studentRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> guardianService.assignStudents(1L, List.of(999L)))
                .isInstanceOf(StudentNotFoundException.class)
                .hasMessageContaining("999");
    }

    @Test
    void shouldDeleteGuardian() {
        guardianService.delete(1L);

        verify(guardianRepository).deleteById(1L);
    }
}
