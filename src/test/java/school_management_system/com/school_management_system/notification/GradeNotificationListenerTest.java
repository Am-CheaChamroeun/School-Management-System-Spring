package school_management_system.com.school_management_system.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import school_management_system.com.school_management_system.grade.ExamType;
import school_management_system.com.school_management_system.grade.GradePostedEvent;

@ExtendWith(MockitoExtension.class)
class GradeNotificationListenerTest {

    @Mock
    private EmailService emailService;

    @Mock
    private NotificationService notificationService;

    @InjectMocks
    private GradeNotificationListener listener;

    @Test
    void shouldSendEmailWithGradeDetailsWhenGradePosted() {
        GradePostedEvent event = new GradePostedEvent(
                "olivia.harris@student.school.edu",
                "Olivia",
                7L,
                "Mathematics",
                ExamType.MIDTERM,
                92,
                "A",
                LocalDate.of(2026, 10, 1));

        listener.onGradePosted(event);

        ArgumentCaptor<String> toCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> subjectCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> bodyCaptor = ArgumentCaptor.forClass(String.class);
        verify(emailService).send(toCaptor.capture(), subjectCaptor.capture(), bodyCaptor.capture());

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
                "olivia.harris@student.school.edu",
                "Olivia",
                null,
                "Mathematics",
                ExamType.MIDTERM,
                92,
                "A",
                LocalDate.of(2026, 10, 1));

        listener.onGradePosted(event);

        verify(notificationService, never()).notify(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any(), anyString());
    }
}
