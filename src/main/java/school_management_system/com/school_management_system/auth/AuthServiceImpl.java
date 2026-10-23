package school_management_system.com.school_management_system.auth;

import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import school_management_system.com.school_management_system.user.User;
import school_management_system.com.school_management_system.user.UserPrincipal;
import school_management_system.com.school_management_system.user.UserRepository;

@Service
public class AuthServiceImpl implements AuthService {

    private final UserRepository userRepository;
    private final RefreshTokenStore refreshTokenStore;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthServiceImpl(
            UserRepository userRepository,
            RefreshTokenStore refreshTokenStore,
            PasswordEncoder passwordEncoder,
            JwtService jwtService) {
        this.userRepository = userRepository;
        this.refreshTokenStore = refreshTokenStore;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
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
