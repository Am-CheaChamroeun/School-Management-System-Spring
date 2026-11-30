package school_management_system.com.school_management_system.notification;

import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import school_management_system.com.school_management_system.announcement.AnnouncementAudience;
import school_management_system.com.school_management_system.announcement.AnnouncementPublishedEvent;
import school_management_system.com.school_management_system.classroom.ClassRoom;
import school_management_system.com.school_management_system.classroom.ClassRoomRepository;
import school_management_system.com.school_management_system.guardian.Guardian;
import school_management_system.com.school_management_system.guardian.GuardianRepository;
import school_management_system.com.school_management_system.student.Student;
import school_management_system.com.school_management_system.student.StudentRepository;
import school_management_system.com.school_management_system.teacher.Teacher;
import school_management_system.com.school_management_system.user.Role;
import school_management_system.com.school_management_system.user.User;
import school_management_system.com.school_management_system.user.UserRepository;

@ExtendWith(MockitoExtension.class)
class AnnouncementNotificationListenerTest {

    @Mock
    private NotificationService notificationService;

    @Mock
    private UserRepository userRepository;

    @Mock
    private StudentRepository studentRepository;

    @Mock
    private GuardianRepository guardianRepository;

    @Mock
    private ClassRoomRepository classRoomRepository;

    @InjectMocks
    private AnnouncementNotificationListener listener;

    private User user(Long id) {
        User user = new User();
        user.setId(id);
        return user;
    }

    @Test
    void shouldNotifyEveryUserOfRoleExceptAuthor() {
        when(userRepository.findByRole(Role.TEACHER)).thenReturn(List.of(user(20L), user(21L)));

        listener.onAnnouncementPublished(
                new AnnouncementPublishedEvent("Staff meeting", AnnouncementAudience.TEACHERS, null, 20L));

        verify(notificationService).notify(21L, NotificationType.ANNOUNCEMENT_POSTED, "New announcement: Staff meeting");
        verify(notificationService, never()).notify(eq(20L), eq(NotificationType.ANNOUNCEMENT_POSTED), anyString());
    }

    @Test
    void shouldNotifyClassRoomStudentsParentsAndHomeroomTeacher() {
        Student student = new Student();
        student.setUser(user(30L));
        Student studentWithoutAccount = new Student();
        Guardian guardian = new Guardian();
        guardian.setUser(user(40L));
        Teacher teacher = new Teacher();
        teacher.setUser(user(20L));
        ClassRoom classRoom = new ClassRoom();
        classRoom.setHomeroomTeacher(teacher);

        when(studentRepository.findByClassRoom_Id(3L)).thenReturn(List.of(student, studentWithoutAccount));
        when(guardianRepository.findByStudents_ClassRoom_Id(3L)).thenReturn(List.of(guardian));
        when(classRoomRepository.findById(3L)).thenReturn(Optional.of(classRoom));

        listener.onAnnouncementPublished(
                new AnnouncementPublishedEvent("Field trip", AnnouncementAudience.CLASSROOM, 3L, 1L));

        verify(notificationService).notify(eq(30L), eq(NotificationType.ANNOUNCEMENT_POSTED), anyString());
        verify(notificationService).notify(eq(40L), eq(NotificationType.ANNOUNCEMENT_POSTED), anyString());
        verify(notificationService).notify(eq(20L), eq(NotificationType.ANNOUNCEMENT_POSTED), anyString());
    }

    @Test
    void shouldNotNotifyAnyoneWhenAuthorIsOnlyRecipient() {
        when(userRepository.findByRole(Role.PARENT)).thenReturn(List.of(user(40L)));

        listener.onAnnouncementPublished(
                new AnnouncementPublishedEvent("Notice", AnnouncementAudience.PARENTS, null, 40L));

        verify(notificationService, never()).notify(anyLong(), eq(NotificationType.ANNOUNCEMENT_POSTED), anyString());
    }
}
