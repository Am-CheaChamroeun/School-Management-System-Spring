package school_management_system.com.school_management_system.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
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
    private RefreshTokenRepository refreshTokenRepository;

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
        verify(refreshTokenRepository).save(any(RefreshToken.class));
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
        RefreshToken existing = new RefreshToken();
        existing.setUser(user);
        existing.setTokenHash("old-hash");
        existing.setExpiresAt(LocalDateTime.now().plusDays(1));
        existing.setRevoked(false);

        when(refreshTokenRepository.findByTokenHash(anyString())).thenReturn(Optional.of(existing));
        when(jwtService.generateAccessToken(any())).thenReturn("new-access-token");
        when(jwtService.generateRefreshToken(any())).thenReturn("new-refresh-token");
        when(jwtService.getAccessTokenExpirationMs()).thenReturn(900000L);
        when(jwtService.getRefreshTokenExpirationMs()).thenReturn(604800000L);

        TokenResponse response = authService.refresh(new RefreshRequest("raw-refresh-token"));

        assertThat(existing.isRevoked()).isTrue();
        assertThat(response.accessToken()).isEqualTo("new-access-token");
        assertThat(response.refreshToken()).isEqualTo("new-refresh-token");
        verify(refreshTokenRepository).save(existing);
        verify(refreshTokenRepository, times(2)).save(any(RefreshToken.class));
    }

    @Test
    void shouldThrowInvalidRefreshTokenWhenNotFound() {
        when(refreshTokenRepository.findByTokenHash(anyString())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.refresh(new RefreshRequest("unknown-token")))
                .isInstanceOf(InvalidRefreshTokenException.class);
    }

    @Test
    void shouldThrowInvalidRefreshTokenWhenRevoked() {
        RefreshToken revoked = new RefreshToken();
        revoked.setUser(adminUser());
        revoked.setRevoked(true);
        revoked.setExpiresAt(LocalDateTime.now().plusDays(1));

        when(refreshTokenRepository.findByTokenHash(anyString())).thenReturn(Optional.of(revoked));

        assertThatThrownBy(() -> authService.refresh(new RefreshRequest("revoked-token")))
                .isInstanceOf(InvalidRefreshTokenException.class);
    }

    @Test
    void shouldThrowInvalidRefreshTokenWhenExpired() {
        RefreshToken expired = new RefreshToken();
        expired.setUser(adminUser());
        expired.setRevoked(false);
        expired.setExpiresAt(LocalDateTime.now().minusMinutes(1));

        when(refreshTokenRepository.findByTokenHash(anyString())).thenReturn(Optional.of(expired));

        assertThatThrownBy(() -> authService.refresh(new RefreshRequest("expired-token")))
                .isInstanceOf(InvalidRefreshTokenException.class);
    }

    @Test
    void shouldRevokeTokenOnLogout() {
        RefreshToken existing = new RefreshToken();
        existing.setUser(adminUser());
        existing.setRevoked(false);

        when(refreshTokenRepository.findByTokenHash(anyString())).thenReturn(Optional.of(existing));

        authService.logout(new RefreshRequest("raw-refresh-token"));

        assertThat(existing.isRevoked()).isTrue();
        verify(refreshTokenRepository).save(existing);
    }

    @Test
    void shouldNoOpOnLogoutWhenTokenAlreadyGone() {
        when(refreshTokenRepository.findByTokenHash(anyString())).thenReturn(Optional.empty());

        authService.logout(new RefreshRequest("unknown-token"));

        verify(refreshTokenRepository, never()).save(any());
    }
}
