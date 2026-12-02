package school_management_system.com.school_management_system.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import school_management_system.com.school_management_system.grade.ExamType;
import school_management_system.com.school_management_system.grade.GradePostedEvent;
import school_management_system.com.school_management_system.guardian.Guardian;
import school_management_system.com.school_management_system.guardian.GuardianRepository;
import school_management_system.com.school_management_system.user.User;

@ExtendWith(MockitoExtension.class)
class GradeNotificationListenerTest {

    @Mock
    private EmailOutbox emailOutbox;

    @Mock
    private NotificationService notificationService;

    @Mock
    private GuardianRepository guardianRepository;

    @Mock
    private NotificationMutes mutes;

    @InjectMocks
    private GradeNotificationListener listener;

    @Test
    void shouldQueueEmailWithGradeDetailsWhenGradePosted() {
        GradePostedEvent event = new GradePostedEvent(
                1L,
                "olivia.harris@student.school.edu",
                "Olivia",
                7L,
                "Mathematics",
                ExamType.MIDTERM,
                92,
                "A",
                LocalDate.of(2026, 10, 1));

        when(guardianRepository.findByStudents_Id(1L)).thenReturn(List.of());

        listener.onGradePosted(event);

        ArgumentCaptor<String> toCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> subjectCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> bodyCaptor = ArgumentCaptor.forClass(String.class);
        verify(emailOutbox).enqueue(toCaptor.capture(), subjectCaptor.capture(), bodyCaptor.capture());

        assertThat(toCaptor.getValue()).isEqualTo("olivia.harris@student.school.edu");
        assertThat(subjectCaptor.getValue()).contains("Mathematics");
        assertThat(bodyCaptor.getValue())
                .contains("Olivia")
                .contains("MIDTERM")
                .contains("92")
                .contains("A")
                .contains("2026-10-01");

        verify(notificationService).notify(7L, NotificationType.GRADE_POSTED, bodyCaptor.getValue());
    }

    @Test
    void shouldSkipInAppNotificationWhenStudentHasNoLinkedAccount() {
        GradePostedEvent event = new GradePostedEvent(
                1L,
                "olivia.harris@student.school.edu",
                "Olivia",
                null,
                "Mathematics",
                ExamType.MIDTERM,
                92,
                "A",
                LocalDate.of(2026, 10, 1));

        when(guardianRepository.findByStudents_Id(1L)).thenReturn(List.of());

        listener.onGradePosted(event);

        verify(notificationService, never()).notify(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any(), anyString());
    }

    @Test
    void shouldNotifyLinkedGuardiansWithAccounts() {
        GradePostedEvent event = new GradePostedEvent(
                1L,
                "olivia.harris@student.school.edu",
                "Olivia",
                7L,
                "Mathematics",
                ExamType.MIDTERM,
                92,
                "A",
                LocalDate.of(2026, 10, 1));

        User guardianUser = new User();
        guardianUser.setId(50L);

        Guardian guardianWithAccount = new Guardian();
        guardianWithAccount.setUser(guardianUser);

        Guardian guardianWithoutAccount = new Guardian();

        when(guardianRepository.findByStudents_Id(1L))
                .thenReturn(List.of(guardianWithAccount, guardianWithoutAccount));

        listener.onGradePosted(event);

        verify(notificationService).notify(
                org.mockito.ArgumentMatchers.eq(50L),
                org.mockito.ArgumentMatchers.eq(NotificationType.GRADE_POSTED),
                anyString());
        verify(notificationService, org.mockito.Mockito.times(2)).notify(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any(), anyString());
    }

    @Test
    void shouldSayThatAGradeWasChangedWhenItIsAnUpdate() {
        GradePostedEvent event = new GradePostedEvent(1L, "olivia@test.invalid", "Olivia", 7L, "Mathematics",
                ExamType.MIDTERM, 70, "C", LocalDate.of(2026, 10, 1), true);
        when(guardianRepository.findByStudents_Id(1L)).thenReturn(List.of());

        listener.onGradePosted(event);

        ArgumentCaptor<String> bodyCaptor = ArgumentCaptor.forClass(String.class);
        verify(emailOutbox).enqueue(org.mockito.ArgumentMatchers.eq("olivia@test.invalid"),
                org.mockito.ArgumentMatchers.startsWith("Grade updated"), bodyCaptor.capture());
        assertThat(bodyCaptor.getValue()).contains("has been changed").contains("70").doesNotContain("A new");
    }
}
