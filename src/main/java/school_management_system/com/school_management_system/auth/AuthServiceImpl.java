package school_management_system.com.school_management_system.auth;

import java.time.LocalDateTime;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.scheduling.annotation.Async;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import school_management_system.com.school_management_system.notification.EmailService;
import school_management_system.com.school_management_system.user.User;
import school_management_system.com.school_management_system.user.UserPrincipal;
import school_management_system.com.school_management_system.user.UserRepository;

@Service
public class AuthServiceImpl implements AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthServiceImpl.class);

    private final UserRepository userRepository;
    private final RefreshTokenStore refreshTokenStore;
    private final PasswordResetTokenStore passwordResetTokenStore;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final EmailService emailService;
    private final SessionRegistry sessions;
    private final long passwordResetTokenExpirationMs;

    public AuthServiceImpl(
            UserRepository userRepository,
            RefreshTokenStore refreshTokenStore,
            PasswordResetTokenStore passwordResetTokenStore,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            EmailService emailService,
            SessionRegistry sessions,
            @Value("${password-reset.token-expiration-ms}") long passwordResetTokenExpirationMs) {
        this.userRepository = userRepository;
        this.refreshTokenStore = refreshTokenStore;
        this.passwordResetTokenStore = passwordResetTokenStore;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.emailService = emailService;
        this.sessions = sessions;
        this.passwordResetTokenExpirationMs = passwordResetTokenExpirationMs;
    }

    @Override
    public TokenResponse login(LoginRequest request) {
        User user = userRepository.findByEmail(request.email())
                .orElseThrow(() -> new BadCredentialsException("Invalid email or password"));

        if (!user.isEnabled() || !passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new BadCredentialsException("Invalid email or password");
        }

        return issueTokenPair(user, UUID.randomUUID().toString());
    }

    @Override
    public TokenResponse refresh(RefreshRequest request) {
        String tokenHash = RefreshTokenHasher.hash(request.refreshToken());
        // Consumed first: of several simultaneous requests only one gets the user ID.
        Long userId = refreshTokenStore.consume(tokenHash)
                .orElseThrow(AuthServiceImpl::invalidRefreshToken);

        User user = userRepository.findById(userId)
                .orElseThrow(AuthServiceImpl::invalidRefreshToken);
        if (!user.isEnabled() || jwtService.extractTokenVersion(request.refreshToken()) != user.getTokenVersion()) {
            throw invalidRefreshToken();
        }
        String sessionId = jwtService.extractSessionId(request.refreshToken());
        if (sessionId != null && sessions.isRevoked(sessionId)) {
            throw invalidRefreshToken();
        }

        return issueTokenPair(user, sessionId != null ? sessionId : UUID.randomUUID().toString());
    }

    @Override
    public void logout(RefreshRequest request) {
        String tokenHash = RefreshTokenHasher.hash(request.refreshToken());
        // Ending the session also stops its access token.
        refreshTokenStore.findUserId(tokenHash).ifPresent(userId -> {
            String sessionId = jwtService.extractSessionId(request.refreshToken());
            if (sessionId != null) {
                sessions.revoke(userId, sessionId, jwtService.getRefreshTokenExpirationMs());
            }
        });
        refreshTokenStore.revoke(tokenHash);
    }

    /**
     * Runs in the background, so the response takes the same time and looks the
     * same whether or not the address has an account. The raw token is never
     * stored or logged, so it is not queued for retry either.
     */
    @Override
    @Async
    public void forgotPassword(ForgotPasswordRequest request) {
        userRepository.findByEmail(request.email()).filter(User::isEnabled).ifPresent(user -> {
            String rawToken = UUID.randomUUID().toString();
            passwordResetTokenStore.store(RefreshTokenHasher.hash(rawToken), user.getId(), passwordResetTokenExpirationMs);

            String subject = "Reset your password";
            String body = "Use this token to reset your password (valid for "
                    + (passwordResetTokenExpirationMs / 60000) + " minutes): " + rawToken;
            try {
                emailService.send(user.getEmail(), subject, body);
            } catch (MailException e) {
                // The exception text can include the message body, so only its type is logged.
                log.error("Password reset email to user {} failed: {}", user.getId(), e.getClass().getSimpleName());
            }
        });
    }

    @Override
    @Transactional
    public void resetPassword(ResetPasswordRequest request) {
        String tokenHash = RefreshTokenHasher.hash(request.token());
        // Consumed first: a reset token works once, even for simultaneous requests.
        Long userId = passwordResetTokenStore.consume(tokenHash)
                .orElseThrow(() -> new InvalidPasswordResetTokenException("Reset token is invalid or expired"));

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new InvalidPasswordResetTokenException("Reset token is invalid or expired"));

        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        user.setPasswordChangedAt(LocalDateTime.now());
        user.invalidateTokens();
        userRepository.save(user);

        refreshTokenStore.revokeAll(userId);
    }

    //   ========================= Private Helper Methods ========================

    private static InvalidRefreshTokenException invalidRefreshToken() {
        return new InvalidRefreshTokenException("Refresh token is invalid, expired, or revoked");
    }

    private TokenResponse issueTokenPair(User user, String sessionId) {
        UserPrincipal principal = new UserPrincipal(user, sessionId);
        String accessToken = jwtService.generateAccessToken(principal);
        String rawRefreshToken = jwtService.generateRefreshToken(principal);

        refreshTokenStore.store(
                RefreshTokenHasher.hash(rawRefreshToken),
                user.getId(),
                jwtService.getRefreshTokenExpirationMs());
        sessions.record(user.getId(), sessionId, RefreshTokenHasher.hash(rawRefreshToken),
                jwtService.getRefreshTokenExpirationMs());

        return TokenResponse.bearer(accessToken, rawRefreshToken, jwtService.getAccessTokenExpirationMs());
    }
}
