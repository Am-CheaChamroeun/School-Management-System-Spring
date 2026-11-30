package school_management_system.com.school_management_system.notification;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import school_management_system.com.school_management_system.guardian.Guardian;
import school_management_system.com.school_management_system.guardian.GuardianRepository;
import school_management_system.com.school_management_system.rollover.RolloverCompletedEvent;
import school_management_system.com.school_management_system.user.User;

@ExtendWith(MockitoExtension.class)
class RolloverNotificationListenerTest {

    @Mock
    private NotificationService notificationService;

    @Mock
    private GuardianRepository guardianRepository;

    @InjectMocks
    private RolloverNotificationListener listener;

    private Guardian guardianWithUser(Long userId) {
        User user = new User();
        user.setId(userId);
        Guardian guardian = new Guardian();
        guardian.setUser(user);
        return guardian;
    }

    @Test
    void shouldNotifyStudentAndGuardiansOfPromotion() {
        when(guardianRepository.findByStudents_Id(1L)).thenReturn(List.of(guardianWithUser(40L)));

        listener.onRolloverCompleted(new RolloverCompletedEvent(
                List.of(new RolloverCompletedEvent.Entry(1L, 30L, "Olivia", "Grade 10 - A"))));

        String message = "Olivia has been promoted to Grade 10 - A for the new school year.";
        verify(notificationService).notify(30L, NotificationType.STUDENT_PROMOTED, message);
        verify(notificationService).notify(40L, NotificationType.STUDENT_PROMOTED, message);
    }

    @Test
    void shouldNotifyGuardiansOfGraduationEvenWhenStudentHasNoAccount() {
        when(guardianRepository.findByStudents_Id(2L)).thenReturn(List.of(guardianWithUser(41L), new Guardian()));

        listener.onRolloverCompleted(new RolloverCompletedEvent(
                List.of(new RolloverCompletedEvent.Entry(2L, null, "Liam", null))));

        verify(notificationService).notify(41L, NotificationType.STUDENT_GRADUATED, "Congratulations! Liam has graduated.");
        verifyNoMoreInteractions(notificationService);
    }
}
