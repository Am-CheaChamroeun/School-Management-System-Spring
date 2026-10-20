package school_management_system.com.school_management_system.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

@ExtendWith(MockitoExtension.class)
class EmailServiceImplTest {

    @Mock
    private JavaMailSender mailSender;

    @Test
    void shouldSendMessageWithGivenToSubjectAndBody() {
        EmailServiceImpl emailService = new EmailServiceImpl(mailSender, "no-reply@school.local");

        emailService.send("student@school.local", "Grade Posted", "You scored 92 on Mathematics.");

        ArgumentCaptor<SimpleMailMessage> captor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(captor.capture());

        SimpleMailMessage sent = captor.getValue();
        assertThat(sent.getFrom()).isEqualTo("no-reply@school.local");
        assertThat(sent.getTo()).containsExactly("student@school.local");
        assertThat(sent.getSubject()).isEqualTo("Grade Posted");
        assertThat(sent.getText()).isEqualTo("You scored 92 on Mathematics.");
    }
}
