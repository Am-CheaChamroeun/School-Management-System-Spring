package school_management_system.com.school_management_system.classroom;

import school_management_system.com.school_management_system.lifecycle.LifecycleRecorder;
import static org.mockito.Mockito.never;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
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

import school_management_system.com.school_management_system.common.exception.ApiException;
import school_management_system.com.school_management_system.student.StudentRepository;
import school_management_system.com.school_management_system.common.response.PageResponse;
import school_management_system.com.school_management_system.teacher.Teacher;
import school_management_system.com.school_management_system.teacher.TeacherNotFoundException;
import school_management_system.com.school_management_system.teacher.TeacherRepository;

@ExtendWith(MockitoExtension.class)
class ClassRoomServiceImplTest {

    @Mock
    private ClassRoomRepository classRoomRepository;

    @Mock
    private TeacherRepository teacherRepository;

    @Mock
    private StudentRepository studentRepository;

    @Mock
    private LifecycleRecorder recorder;

    @InjectMocks
    private ClassRoomServiceImpl classRoomService;

    @Test
    void shouldReturnClassRoomResponseWhenIdExists() {
        ClassRoom classRoom = new ClassRoom();
        classRoom.setId(1L);
        classRoom.setName("Grade 10 - A");
        classRoom.setGradeLevel(10);
        classRoom.setCapacity(35);

        when(classRoomRepository.findById(1L)).thenReturn(Optional.of(classRoom));

        ClassRoomResponse result = classRoomService.getById(1L);

        assertThat(result.getId()).isEqualTo(1L);
        assertThat(result.getName()).isEqualTo("Grade 10 - A");
        assertThat(result.getHomeroomTeacher()).isNull();
    }

    @Test
    void shouldThrowWhenIdDoesNotExist() {
        when(classRoomRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> classRoomService.getById(999L))
                .isInstanceOf(ClassRoomNotFoundException.class)
                .hasMessageContaining("999");
    }

    @Test
    void shouldCreateClassRoomWithoutTeacher() {
        ClassRoomRequest request = new ClassRoomRequest();
        request.setName("Grade 1 - A");
        request.setGradeLevel(1);
        request.setCapacity(25);

        ClassRoom saved = new ClassRoom();
        saved.setId(1L);
        saved.setName("Grade 1 - A");
        saved.setGradeLevel(1);
        saved.setCapacity(25);

        when(classRoomRepository.save(any(ClassRoom.class))).thenReturn(saved);

        ClassRoomResponse result = classRoomService.create(request);

        assertThat(result.getId()).isEqualTo(1L);
        assertThat(result.getHomeroomTeacher()).isNull();
    }

    @Test
    void shouldCreateClassRoomWithTeacher() {
        ClassRoomRequest request = new ClassRoomRequest();
        request.setName("Grade 10 - A");
        request.setGradeLevel(10);
        request.setCapacity(35);
        request.setTeacherId(3L);

        Teacher teacher = new Teacher();
        teacher.setId(3L);
        teacher.setFirstName("Sarah");
        teacher.setLastName("Johnson");

        when(teacherRepository.findById(3L)).thenReturn(Optional.of(teacher));
        when(classRoomRepository.save(any(ClassRoom.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ClassRoomResponse result = classRoomService.create(request);

        assertThat(result.getHomeroomTeacher()).isNotNull();
        assertThat(result.getHomeroomTeacher().getId()).isEqualTo(3L);
        assertThat(result.getHomeroomTeacher().getFirstName()).isEqualTo("Sarah");
    }

    @Test
    void shouldReturnPagedClassRooms() {
        ClassRoom classRoom = new ClassRoom();
        classRoom.setId(1L);
        classRoom.setName("Grade 10 - A");
        classRoom.setGradeLevel(10);
        classRoom.setCapacity(35);

        Page<ClassRoom> page = new PageImpl<>(List.of(classRoom), PageRequest.of(0, 10, Sort.by("id")), 1);
        when(classRoomRepository.findAll(PageRequest.of(0, 10, Sort.by("id")))).thenReturn(page);

        PageResponse<ClassRoomResponse> result = classRoomService.getAll(1, 10);

        assertThat(result.getData()).hasSize(1);
        assertThat(result.getMetadata().getTotalElements()).isEqualTo(1);
        assertThat(result.getMetadata().getPage()).isEqualTo(1);
    }

    @Test
    void shouldAssignTeacherOnUpdate() {
        ClassRoom classRoom = new ClassRoom();
        classRoom.setId(1L);
        classRoom.setName("Grade 10 - A");
        classRoom.setGradeLevel(10);
        classRoom.setCapacity(35);

        Teacher teacher = new Teacher();
        teacher.setId(3L);
        teacher.setFirstName("Sarah");
        teacher.setLastName("Johnson");

        ClassRoomRequest request = new ClassRoomRequest();
        request.setName("Grade 10 - A");
        request.setGradeLevel(10);
        request.setCapacity(35);
        request.setTeacherId(3L);

        when(classRoomRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(classRoom));
        when(teacherRepository.findById(3L)).thenReturn(Optional.of(teacher));
        when(classRoomRepository.save(any(ClassRoom.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ClassRoomResponse result = classRoomService.update(1L, request);

        assertThat(result.getHomeroomTeacher().getId()).isEqualTo(3L);
        assertThat(classRoom.getHomeroomTeacher()).isEqualTo(teacher);
    }

    @Test
    void shouldThrowWhenAssigningNonExistentTeacher() {
        ClassRoom classRoom = new ClassRoom();
        classRoom.setId(1L);

        ClassRoomRequest request = new ClassRoomRequest();
        request.setName("Grade 10 - A");
        request.setGradeLevel(10);
        request.setCapacity(35);
        request.setTeacherId(999L);

        when(classRoomRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(classRoom));
        when(teacherRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> classRoomService.update(1L, request))
                .isInstanceOf(TeacherNotFoundException.class)
                .hasMessageContaining("999");
    }

    @Test
    void shouldDeleteClassRoom() {
        classRoomService.delete(1L);

        verify(classRoomRepository).deleteById(1L);
    }

    @Test
    void shouldNotShrinkCapacityBelowTheStudentsAlreadyThere() {
        ClassRoom classRoom = new ClassRoom();
        classRoom.setId(1L);
        classRoom.setCapacity(30);
        when(classRoomRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(classRoom));
        when(studentRepository.countByClassRoom_Id(1L)).thenReturn(25L);
        ClassRoomRequest request = new ClassRoomRequest();
        request.setName("Grade 5 - A");
        request.setGradeLevel(5);
        request.setCapacity(20);

        assertThatThrownBy(() -> classRoomService.update(1L, request))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("25");
        verify(classRoomRepository, never()).save(any(ClassRoom.class));
    }
}
