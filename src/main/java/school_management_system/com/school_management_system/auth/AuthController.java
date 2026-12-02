package school_management_system.com.school_management_system.auth;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

@RestController
@RequestMapping("api/auth")
public class AuthController {

    private final AuthService authService;
    private final AuthThrottle authThrottle;

    public AuthController(AuthService authService, AuthThrottle authThrottle) {
        this.authService = authService;
        this.authThrottle = authThrottle;
    }

    @Operation(summary = "Sign in", description = "Answers 429 with Retry-After after repeated failures.")
    @PostMapping("/login")
    public TokenResponse login(@Valid @RequestBody LoginRequest request, HttpServletRequest http) {
        authThrottle.beforeLogin(request.email(), http.getRemoteAddr());
        TokenResponse response = authService.login(request);
        authThrottle.loginSucceeded(request.email(), http.getRemoteAddr());
        return response;
    }

    @Operation(summary = "Exchange a refresh token for a new pair", description = "Each refresh token works once.")
    @PostMapping("/refresh")
    public TokenResponse refresh(@Valid @RequestBody RefreshRequest request) {
        return authService.refresh(request);
    }

    @Operation(summary = "Revoke the submitted refresh token")
    @PostMapping("/logout")
    public void logout(@Valid @RequestBody RefreshRequest request) {
        authService.logout(request);
    }

    @Operation(summary = "Request a password reset email",
            description = "Always answers 200, whether or not the address has an account.")
    @PostMapping("/forgot-password")
    public void forgotPassword(@Valid @RequestBody ForgotPasswordRequest request, HttpServletRequest http) {
        authThrottle.beforeForgotPassword(request.email(), http.getRemoteAddr());
        authService.forgotPassword(request);
    }

    @Operation(summary = "Set a new password with a reset token", description = "Signs the account out everywhere.")
    @PostMapping("/reset-password")
    public void resetPassword(@Valid @RequestBody ResetPasswordRequest request, HttpServletRequest http) {
        authThrottle.beforeResetPassword(http.getRemoteAddr());
        authService.resetPassword(request);
    }
}
