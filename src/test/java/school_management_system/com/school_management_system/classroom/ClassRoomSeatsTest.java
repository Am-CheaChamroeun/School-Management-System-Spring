package school_management_system.com.school_management_system.classroom;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import school_management_system.com.school_management_system.common.exception.ApiException;
import school_management_system.com.school_management_system.student.StudentRepository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ClassRoomSeatsTest {

    @Mock
    private ClassRoomRepository classRoomRepository;

    @Mock
    private StudentRepository studentRepository;

    @InjectMocks
    private ClassRoomSeats seats;

    @Test
    void shouldRefuseASeatInAFullClassRoom() {
        when(classRoomRepository.findByIdForUpdate(2L)).thenReturn(Optional.of(classRoom(1)));
        when(studentRepository.countByClassRoom_Id(2L)).thenReturn(1L);

        assertThatThrownBy(() -> seats.claim(2L))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("full");
    }

    @Test
    void shouldGiveTheLastFreeSeat() {
        ClassRoom classRoom = classRoom(2);
        when(classRoomRepository.findByIdForUpdate(2L)).thenReturn(Optional.of(classRoom));
        when(studentRepository.countByClassRoom_Id(2L)).thenReturn(1L);

        assertThat(seats.claim(2L)).isSameAs(classRoom);
    }

    private ClassRoom classRoom(int capacity) {
        ClassRoom classRoom = new ClassRoom();
        classRoom.setId(2L);
        classRoom.setName("Grade 5 - A");
        classRoom.setCapacity(capacity);
        return classRoom;
    }
}
