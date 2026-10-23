package school_management_system.com.school_management_system.auth;

import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import school_management_system.com.school_management_system.notification.EmailService;
import school_management_system.com.school_management_system.user.User;
import school_management_system.com.school_management_system.user.UserPrincipal;
import school_management_system.com.school_management_system.user.UserRepository;

@Service
public class AuthServiceImpl implements AuthService {

    private final UserRepository userRepository;
    private final RefreshTokenStore refreshTokenStore;
    private final PasswordResetTokenStore passwordResetTokenStore;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final EmailService emailService;
    private final long passwordResetTokenExpirationMs;

    public AuthServiceImpl(
            UserRepository userRepository,
            RefreshTokenStore refreshTokenStore,
            PasswordResetTokenStore passwordResetTokenStore,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            EmailService emailService,
            @Value("${password-reset.token-expiration-ms}") long passwordResetTokenExpirationMs) {
        this.userRepository = userRepository;
        this.refreshTokenStore = refreshTokenStore;
        this.passwordResetTokenStore = passwordResetTokenStore;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.emailService = emailService;
        this.passwordResetTokenExpirationMs = passwordResetTokenExpirationMs;
    }

    @Override
    public TokenResponse login(LoginRequest request) {
        User user = userRepository.findByEmail(request.email())
                .orElseThrow(() -> new BadCredentialsException("Invalid email or password"));

        if (!user.isEnabled() || !passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new BadCredentialsException("Invalid email or password");
        }

        return issueTokenPair(user);
    }

    @Override
    public TokenResponse refresh(RefreshRequest request) {
        String tokenHash = RefreshTokenHasher.hash(request.refreshToken());
        Long userId = refreshTokenStore.findUserId(tokenHash)
                .orElseThrow(() -> new InvalidRefreshTokenException("Refresh token is invalid, expired, or revoked"));

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new InvalidRefreshTokenException("Refresh token is invalid, expired, or revoked"));

        refreshTokenStore.revoke(tokenHash);

        return issueTokenPair(user);
    }

    @Override
    public void logout(RefreshRequest request) {
        refreshTokenStore.revoke(RefreshTokenHasher.hash(request.refreshToken()));
    }

    @Override
    public void forgotPassword(ForgotPasswordRequest request) {
        // Always behave the same whether or not the email exists, so a caller
        // can't use this endpoint to probe which emails have accounts.
        userRepository.findByEmail(request.email()).ifPresent(user -> {
            String rawToken = UUID.randomUUID().toString();
            passwordResetTokenStore.store(RefreshTokenHasher.hash(rawToken), user.getId(), passwordResetTokenExpirationMs);

            String subject = "Reset your password";
            String body = "Use this token to reset your password (valid for "
                    + (passwordResetTokenExpirationMs / 60000) + " minutes): " + rawToken;
            emailService.send(user.getEmail(), subject, body);
        });
    }

    @Override
    public void resetPassword(ResetPasswordRequest request) {
        String tokenHash = RefreshTokenHasher.hash(request.token());
        Long userId = passwordResetTokenStore.findUserId(tokenHash)
                .orElseThrow(() -> new InvalidPasswordResetTokenException("Reset token is invalid or expired"));

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new InvalidPasswordResetTokenException("Reset token is invalid or expired"));

        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        userRepository.save(user);

        passwordResetTokenStore.invalidate(tokenHash);
    }

    //   ========================= Private Helper Methods ========================

    private TokenResponse issueTokenPair(User user) {
        UserPrincipal principal = new UserPrincipal(user);
        String accessToken = jwtService.generateAccessToken(principal);
        String rawRefreshToken = jwtService.generateRefreshToken(principal);

        refreshTokenStore.store(
                RefreshTokenHasher.hash(rawRefreshToken),
                user.getId(),
                jwtService.getRefreshTokenExpirationMs());

        return TokenResponse.bearer(accessToken, rawRefreshToken, jwtService.getAccessTokenExpirationMs());
    }
}
