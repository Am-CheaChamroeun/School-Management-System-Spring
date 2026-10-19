package school_management_system.com.school_management_system.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;

import school_management_system.com.school_management_system.user.Role;
import school_management_system.com.school_management_system.user.User;
import school_management_system.com.school_management_system.user.UserRepository;

@ExtendWith(MockitoExtension.class)
class AuthServiceImplTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private RefreshTokenStore refreshTokenStore;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtService jwtService;

    @InjectMocks
    private AuthServiceImpl authService;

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

        when(refreshTokenStore.findUserId(anyString())).thenReturn(Optional.of(1L));
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(jwtService.generateAccessToken(any())).thenReturn("new-access-token");
        when(jwtService.generateRefreshToken(any())).thenReturn("new-refresh-token");
        when(jwtService.getAccessTokenExpirationMs()).thenReturn(900000L);
        when(jwtService.getRefreshTokenExpirationMs()).thenReturn(604800000L);

        TokenResponse response = authService.refresh(new RefreshRequest("raw-refresh-token"));

        assertThat(response.accessToken()).isEqualTo("new-access-token");
        assertThat(response.refreshToken()).isEqualTo("new-refresh-token");
        verify(refreshTokenStore).revoke(anyString());
        verify(refreshTokenStore).store(anyString(), eq(1L), eq(604800000L));
    }

    @Test
    void shouldThrowInvalidRefreshTokenWhenNotFound() {
        when(refreshTokenStore.findUserId(anyString())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.refresh(new RefreshRequest("unknown-token")))
                .isInstanceOf(InvalidRefreshTokenException.class);
    }

    @Test
    void shouldThrowInvalidRefreshTokenWhenUserGone() {
        when(refreshTokenStore.findUserId(anyString())).thenReturn(Optional.of(1L));
        when(userRepository.findById(1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.refresh(new RefreshRequest("raw-refresh-token")))
                .isInstanceOf(InvalidRefreshTokenException.class);
    }

    @Test
    void shouldRevokeTokenOnLogout() {
        authService.logout(new RefreshRequest("raw-refresh-token"));

        verify(refreshTokenStore).revoke(anyString());
    }
}
