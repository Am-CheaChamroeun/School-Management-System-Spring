package school_management_system.com.school_management_system.notification;

import java.time.LocalDateTime;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** An email waiting to be sent. Saved with the change that caused it, delivered later. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "email_outbox")
public class OutboxEmail {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String recipient;
    private String subject;
    private String body;

    @Enumerated(EnumType.STRING)
    private OutboxStatus status;

    private int attempts;
    private LocalDateTime nextAttemptAt;

    // The kind of error only: mail server messages can contain addresses.
    private String lastError;

    private LocalDateTime createdAt;
    private LocalDateTime sentAt;
}
