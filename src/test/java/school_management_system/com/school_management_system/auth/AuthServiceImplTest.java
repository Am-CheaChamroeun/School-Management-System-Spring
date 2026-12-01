package school_management_system.com.school_management_system.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;

import school_management_system.com.school_management_system.notification.EmailService;
import school_management_system.com.school_management_system.user.Role;
import school_management_system.com.school_management_system.user.User;
import school_management_system.com.school_management_system.user.UserRepository;

@ExtendWith(MockitoExtension.class)
class AuthServiceImplTest {

    private static final long PASSWORD_RESET_TOKEN_EXPIRATION_MS = 900000L;

    @Mock
    private UserRepository userRepository;

    @Mock
    private RefreshTokenStore refreshTokenStore;

    @Mock
    private PasswordResetTokenStore passwordResetTokenStore;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtService jwtService;

    @Mock
    private EmailService emailService;

    @Mock
    private SessionRegistry sessionRegistry;

    private AuthServiceImpl authService;

    @BeforeEach
    void setUp() {
        authService = new AuthServiceImpl(
                userRepository, refreshTokenStore, passwordResetTokenStore, passwordEncoder, jwtService,
                new PasswordResetSender(passwordResetTokenStore, emailService, PASSWORD_RESET_TOKEN_EXPIRATION_MS),
                sessionRegistry);
    }

    private User adminUser() {
        User user = new User();
        user.setId(1L);
        user.setEmail("admin@school.local");
        user.setPasswordHash("hashed");
        user.setRole(Role.ADMIN);
        user.setEnabled(true);
        return user;
    }

    @Test
    void shouldLoginSuccessfullyWithCorrectCredentials() {
        User user = adminUser();
        LoginRequest request = new LoginRequest("admin@school.local", "correct-password");

        when(userRepository.findByEmail("admin@school.local")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("correct-password", "hashed")).thenReturn(true);
        when(jwtService.generateAccessToken(any())).thenReturn("access-token");
        when(jwtService.generateRefreshToken(any())).thenReturn("refresh-token");
        when(jwtService.getAccessTokenExpirationMs()).thenReturn(900000L);
        when(jwtService.getRefreshTokenExpirationMs()).thenReturn(604800000L);

        TokenResponse response = authService.login(request);

        assertThat(response.accessToken()).isEqualTo("access-token");
        assertThat(response.refreshToken()).isEqualTo("refresh-token");
        assertThat(response.tokenType()).isEqualTo("Bearer");
        verify(refreshTokenStore).store(anyString(), eq(1L), eq(604800000L));
    }

    @Test
    void shouldThrowBadCredentialsWhenEmailNotFound() {
        when(userRepository.findByEmail("nobody@school.local")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.login(new LoginRequest("nobody@school.local", "whatever")))
                .isInstanceOf(BadCredentialsException.class);
    }

    @Test
    void shouldThrowBadCredentialsWhenPasswordWrong() {
        User user = adminUser();
        when(userRepository.findByEmail("admin@school.local")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("wrong-password", "hashed")).thenReturn(false);

        assertThatThrownBy(() -> authService.login(new LoginRequest("admin@school.local", "wrong-password")))
                .isInstanceOf(BadCredentialsException.class);
    }

    @Test
    void shouldThrowBadCredentialsWhenUserDisabled() {
        User user = adminUser();
        user.setEnabled(false);
        when(userRepository.findByEmail("admin@school.local")).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> authService.login(new LoginRequest("admin@school.local", "correct-password")))
                .isInstanceOf(BadCredentialsException.class);
    }

    @Test
    void shouldRotateRefreshTokenOnRefresh() {
        User user = adminUser();

        when(refreshTokenStore.consume(anyString())).thenReturn(Optional.of(1L));
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(jwtService.generateAccessToken(any())).thenReturn("new-access-token");
        when(jwtService.generateRefreshToken(any())).thenReturn("new-refresh-token");
        when(jwtService.getAccessTokenExpirationMs()).thenReturn(900000L);
        when(jwtService.getRefreshTokenExpirationMs()).thenReturn(604800000L);

        TokenResponse response = authService.refresh(new RefreshRequest("raw-refresh-token"));

        assertThat(response.accessToken()).isEqualTo("new-access-token");
        assertThat(response.refreshToken()).isEqualTo("new-refresh-token");
        verify(refreshTokenStore).consume(anyString());
        verify(refreshTokenStore).store(anyString(), eq(1L), eq(604800000L));
    }

    @Test
    void shouldThrowInvalidRefreshTokenWhenNotFound() {
        when(refreshTokenStore.consume(anyString())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.refresh(new RefreshRequest("unknown-token")))
                .isInstanceOf(InvalidRefreshTokenException.class);
    }

    @Test
    void shouldThrowInvalidRefreshTokenWhenUserGone() {
        when(refreshTokenStore.consume(anyString())).thenReturn(Optional.of(1L));
        when(userRepository.findById(1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.refresh(new RefreshRequest("raw-refresh-token")))
                .isInstanceOf(InvalidRefreshTokenException.class);
    }

    @Test
    void shouldRevokeTokenOnLogout() {
        authService.logout(new RefreshRequest("raw-refresh-token"));

        verify(refreshTokenStore).revoke(anyString());
    }

    @Test
    void shouldEmailResetTokenWhenEmailExists() {
        User user = adminUser();

        when(userRepository.findByEmail("admin@school.local")).thenReturn(Optional.of(user));

        authService.forgotPassword(new ForgotPasswordRequest("admin@school.local"));

        verify(passwordResetTokenStore).store(anyString(), eq(1L), eq(PASSWORD_RESET_TOKEN_EXPIRATION_MS));
        verify(emailService).send(eq("admin@school.local"), anyString(), anyString());
    }

    @Test
    void shouldDoNothingWhenForgotPasswordEmailDoesNotExist() {
        when(userRepository.findByEmail("nobody@school.local")).thenReturn(Optional.empty());

        authService.forgotPassword(new ForgotPasswordRequest("nobody@school.local"));

        verify(emailService, org.mockito.Mockito.never()).send(anyString(), anyString(), anyString());
    }

    @Test
    void shouldResetPasswordWithValidTokenAndInvalidateIt() {
        User user = adminUser();

        when(passwordResetTokenStore.consume(anyString())).thenReturn(Optional.of(1L));
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(passwordEncoder.encode("new-password123")).thenReturn("new-hashed");

        authService.resetPassword(new ResetPasswordRequest("raw-reset-token", "new-password123"));

        assertThat(user.getPasswordHash()).isEqualTo("new-hashed");
        verify(passwordResetTokenStore).consume(anyString());
        verify(refreshTokenStore).revokeAll(1L);
        assertThat(user.getTokenVersion()).isEqualTo(1);
    }

    @Test
    void shouldThrowInvalidPasswordResetTokenWhenTokenNotFound() {
        when(passwordResetTokenStore.consume(anyString())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.resetPassword(new ResetPasswordRequest("unknown-token", "new-password123")))
                .isInstanceOf(InvalidPasswordResetTokenException.class);
    }

    // ---- Audit H3, H5, H6 ----

    @Test
    void shouldRefuseToRefreshADisabledAccount() {
        User user = adminUser();
        user.setEnabled(false);
        when(refreshTokenStore.consume(anyString())).thenReturn(Optional.of(1L));
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> authService.refresh(new RefreshRequest("raw-refresh-token")))
                .isInstanceOf(InvalidRefreshTokenException.class);

        verify(refreshTokenStore, org.mockito.Mockito.never())
                .store(anyString(), org.mockito.ArgumentMatchers.anyLong(), org.mockito.ArgumentMatchers.anyLong());
    }

    @Test
    void shouldRefuseARefreshTokenIssuedBeforeThePasswordChanged() {
        User user = adminUser();
        user.invalidateTokens();
        when(refreshTokenStore.consume(anyString())).thenReturn(Optional.of(1L));
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(jwtService.extractTokenVersion("old-token")).thenReturn(0);

        assertThatThrownBy(() -> authService.refresh(new RefreshRequest("old-token")))
                .isInstanceOf(InvalidRefreshTokenException.class);
    }
}
