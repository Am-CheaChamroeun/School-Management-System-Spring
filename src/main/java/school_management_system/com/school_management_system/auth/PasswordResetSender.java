package school_management_system.com.school_management_system.auth;

import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.stereotype.Component;

import school_management_system.com.school_management_system.notification.EmailService;
import school_management_system.com.school_management_system.user.User;

/**
 * Creates a one-time reset token and emails it. The raw token is never stored
 * or logged, so a failed email is not queued for retry either.
 */
@Component
class PasswordResetSender {

    private static final Logger log = LoggerFactory.getLogger(PasswordResetSender.class);

    private final PasswordResetTokenStore tokenStore;
    private final EmailService emailService;
    private final long expirationMs;

    PasswordResetSender(PasswordResetTokenStore tokenStore, EmailService emailService,
            @Value("${password-reset.token-expiration-ms}") long expirationMs) {
        this.tokenStore = tokenStore;
        this.emailService = emailService;
        this.expirationMs = expirationMs;
    }

    void send(User user) {
        String rawToken = UUID.randomUUID().toString();
        tokenStore.store(RefreshTokenHasher.hash(rawToken), user.getId(), expirationMs);

        String body = "Use this token to reset your password (valid for "
                + (expirationMs / 60000) + " minutes): " + rawToken;
        try {
            emailService.send(user.getEmail(), "Reset your password", body);
        } catch (MailException e) {
            // The exception text can include the message body, so only its type is logged.
            log.error("Password reset email to user {} failed: {}", user.getId(), e.getClass().getSimpleName());
        }
    }
}
