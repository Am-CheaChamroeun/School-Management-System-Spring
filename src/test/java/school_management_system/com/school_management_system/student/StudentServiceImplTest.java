package school_management_system.com.school_management_system.student;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import school_management_system.com.school_management_system.classroom.ClassRoom;
import school_management_system.com.school_management_system.classroom.ClassRoomNotFoundException;
import school_management_system.com.school_management_system.classroom.ClassRoomRepository;
import school_management_system.com.school_management_system.common.response.PageResponse;

@ExtendWith(MockitoExtension.class)
class StudentServiceImplTest {

    @Mock
    private StudentRepository studentRepository;

    @Mock
    private ClassRoomRepository classRoomRepository;

    @InjectMocks
    private StudentServiceImpl studentService;

    @Test
    void shouldReturnStudentResponseWhenIdExists() {
        Student student = new Student();
        student.setId(1L);
        student.setFirstName("Olivia");
        student.setLastName("Harris");
        student.setEmail("olivia.harris@student.school.edu");

        when(studentRepository.findById(1L)).thenReturn(Optional.of(student));

        StudentResponse result = studentService.getById(1L);

        assertThat(result.getId()).isEqualTo(1L);
        assertThat(result.getFirstName()).isEqualTo("Olivia");
        assertThat(result.getEmail()).isEqualTo("olivia.harris@student.school.edu");
    }

    @Test
    void shouldThrowWhenIdDoesNotExist() {
        when(studentRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> studentService.getById(999L))
                .isInstanceOf(StudentNotFoundException.class)
                .hasMessageContaining("999");
    }

    @Test
    void shouldCreateAndReturnStudent() {
        StudentRequest request = new StudentRequest();
        request.setFirstName("Liam");
        request.setLastName("Walker");
        request.setEmail("liam.walker@student.school.edu");
        request.setDateOfBirth(LocalDate.of(2010, 7, 22));

        Student saved = new Student();
        saved.setId(5L);
        saved.setFirstName("Liam");
        saved.setLastName("Walker");
        saved.setEmail("liam.walker@student.school.edu");

        when(studentRepository.save(org.mockito.ArgumentMatchers.any(Student.class))).thenReturn(saved);

        StudentResponse result = studentService.create(request);

        assertThat(result.getId()).isEqualTo(5L);
        assertThat(result.getFirstName()).isEqualTo("Liam");
    }

    @Test
    void shouldReturnPagedStudents() {
        Student student = new Student();
        student.setId(1L);
        student.setFirstName("Olivia");
        student.setLastName("Harris");
        student.setEmail("olivia.harris@student.school.edu");

        Page<Student> page = new PageImpl<>(java.util.List.of(student), PageRequest.of(0, 10), 1);
        when(studentRepository.findAll(PageRequest.of(0, 10))).thenReturn(page);

        PageResponse<StudentResponse> result = studentService.getAll(1, 10);

        assertThat(result.getData()).hasSize(1);
        assertThat(result.getMetadata().getTotalElements()).isEqualTo(1);
        assertThat(result.getMetadata().getPage()).isEqualTo(1);
    }

    @Test
    void shouldDeleteStudent() {
        studentService.delete(1L);

        verify(studentRepository).deleteById(1L);
    }

    @Test
    void shouldAssignClassRoomOnCreate() {
        StudentRequest request = new StudentRequest();
        request.setFirstName("Noah");
        request.setLastName("Allen");
        request.setEmail("noah.allen@student.school.edu");
        request.setClassRoomId(2L);

        ClassRoom classRoom = new ClassRoom();
        classRoom.setId(2L);
        classRoom.setName("Grade 5 - A");

        when(classRoomRepository.findById(2L)).thenReturn(Optional.of(classRoom));
        when(studentRepository.save(any(Student.class))).thenAnswer(invocation -> invocation.getArgument(0));

        StudentResponse result = studentService.create(request);

        assertThat(result.getClassRoom()).isNotNull();
        assertThat(result.getClassRoom().getId()).isEqualTo(2L);
        assertThat(result.getClassRoom().getName()).isEqualTo("Grade 5 - A");
    }

    @Test
    void shouldThrowWhenAssigningNonExistentClassRoom() {
        StudentRequest request = new StudentRequest();
        request.setFirstName("Noah");
        request.setLastName("Allen");
        request.setEmail("noah.allen@student.school.edu");
        request.setClassRoomId(999L);

        when(classRoomRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> studentService.create(request))
                .isInstanceOf(ClassRoomNotFoundException.class)
                .hasMessageContaining("999");
    }
}
