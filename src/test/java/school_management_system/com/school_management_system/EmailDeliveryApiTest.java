package school_management_system.com.school_management_system;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mail.MailSendException;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import school_management_system.com.school_management_system.notification.EmailOutbox;
import school_management_system.com.school_management_system.notification.EmailService;
import school_management_system.com.school_management_system.notification.OutboxEmail;
import school_management_system.com.school_management_system.notification.OutboxEmailRepository;
import school_management_system.com.school_management_system.notification.OutboxStatus;
import school_management_system.com.school_management_system.support.ApiTestBase;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

/** Regression tests for audit findings M11 and L14, with the mail server replaced by a stand-in. */
class EmailDeliveryApiTest extends ApiTestBase {

    @MockitoBean
    private EmailService mailServer;

    @Autowired
    private EmailOutbox outbox;

    @Autowired
    private OutboxEmailRepository queue;

    @BeforeEach
    void emptyQueue() {
        queue.deleteAll();
        reset(mailServer);
    }

    private OutboxEmail onlyMessageTo(String recipient) {
        List<OutboxEmail> messages = queue.findAll().stream()
                .filter(email -> email.getRecipient().equals(recipient)).toList();
        assertThat(messages).hasSize(1);
        return messages.get(0);
    }

    private void makeDue(OutboxEmail email) {
        email.setNextAttemptAt(LocalDateTime.now().minusSeconds(1));
        queue.save(email);
    }

    @Test
    void m11_aMailOutageKeepsTheInAppNoticeAndRetriesTheEmail() {
        Person student = newStudent(null);
        long enrollment = enroll(student.id(), newSubject(newTeacher()), newTerm());
        doThrow(new MailSendException("server down")).when(mailServer).send(anyString(), anyString(), anyString());

        long grade = admin.post("/api/grades", Map.of("enrollmentId", enrollment, "examType", "FINAL",
                "score", 90, "examDate", LocalDate.now().toString())).id();

        await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> {
            assertThat(student.api().get("/api/notifications").expect(200).body().get("data").size()).isEqualTo(1);
            onlyMessageTo(student.email());
        });

        outbox.sendDue();
        OutboxEmail failed = onlyMessageTo(student.email());
        assertThat(failed.getStatus()).isEqualTo(OutboxStatus.PENDING);
        assertThat(failed.getAttempts()).isEqualTo(1);
        assertThat(failed.getNextAttemptAt()).isAfter(LocalDateTime.now());

        // Not due yet, so nothing is sent again immediately.
        outbox.sendDue();
        verify(mailServer, times(1)).send(eq(student.email()), anyString(), anyString());

        reset(mailServer);
        makeDue(failed);
        outbox.sendDue();
        OutboxEmail sent = onlyMessageTo(student.email());
        assertThat(sent.getStatus()).isEqualTo(OutboxStatus.SENT);
        assertThat(sent.getSentAt()).isNotNull();
        assertThat(sent.getBody()).isEmpty();

        // L14: changing the score tells the family again.
        queue.deleteAll();
        admin.put("/api/grades/" + grade, Map.of("enrollmentId", enrollment, "examType", "FINAL",
                "score", 60, "examDate", LocalDate.now().toString(), "reason", "Re-marked")).expect(200);
        await().atMost(Duration.ofSeconds(10)).untilAsserted(() ->
                assertThat(onlyMessageTo(student.email()).getSubject()).startsWith("Grade updated"));
    }

    @Test
    void m11_deliveryStopsAfterTheLastAllowedAttempt() {
        doThrow(new MailSendException("server down")).when(mailServer).send(anyString(), anyString(), anyString());
        outbox.enqueue("someone@test.invalid", "Subject", "Body");

        for (int attempt = 0; attempt < 8; attempt++) {
            makeDue(onlyMessageTo("someone@test.invalid"));
            outbox.sendDue();
        }

        OutboxEmail email = onlyMessageTo("someone@test.invalid");
        assertThat(email.getStatus()).isEqualTo(OutboxStatus.FAILED);
        assertThat(email.getAttempts()).isEqualTo(5);
        assertThat(email.getLastError()).isEqualTo("MailSendException");
        verify(mailServer, times(5)).send(anyString(), anyString(), anyString());
    }

    @Test
    void m11_sendersWorkingAtTheSameTimeDoNotSendAMessageTwice() {
        for (int i = 0; i < 10; i++) {
            outbox.enqueue("person" + i + "@test.invalid", "Subject", "Body");
        }
        doAnswer(call -> {
            Thread.sleep(20);
            return null;
        }).when(mailServer).send(anyString(), anyString(), anyString());

        inParallel(4, i -> {
            outbox.sendDue();
            return admin.get("/api/terms");
        });

        verify(mailServer, times(10)).send(anyString(), anyString(), anyString());
        assertThat(queue.findAll()).allMatch(email -> email.getStatus() == OutboxStatus.SENT);
    }
}
