package school_management_system.com.school_management_system;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import school_management_system.com.school_management_system.auth.JwtService;
import school_management_system.com.school_management_system.support.ApiClient;
import school_management_system.com.school_management_system.support.ApiTestBase;
import school_management_system.com.school_management_system.user.Role;
import school_management_system.com.school_management_system.user.User;
import school_management_system.com.school_management_system.user.UserPrincipal;
import school_management_system.com.school_management_system.user.UserRepository;

/** Regression tests for audit findings H3 to H7, M16 and M17, with real Redis and PostgreSQL. */
class AuthSecurityApiTest extends ApiTestBase {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private JwtService jwtService;

    private ApiClient.Response refresh(String token) {
        return anonymous.post("/api/auth/refresh", Map.of("refreshToken", token));
    }

    private ApiClient.Response login(String email, String password) {
        return anonymous.post("/api/auth/login", Map.of("email", email, "password", password));
    }

    @Test
    void h3_oneRefreshTokenCanBeUsedOnlyOnceEvenInParallel() {
        String token = newStudent(null).api().refreshToken();

        List<ApiClient.Response> responses = inParallel(10, i -> refresh(token));

        assertThat(count(responses, 200)).isEqualTo(1);
        assertThat(count(responses, 401)).isEqualTo(9);
    }

    @Test
    void h4_aRefreshAlwaysIssuesANewTokenAndRetiresTheOldOne() {
        String first = newStudent(null).api().refreshToken();

        String second = refresh(first).expect(200).body().get("refreshToken").asString();

        assertThat(second).isNotEqualTo(first);
        refresh(first).expect(401);
        refresh(second).expect(200);
    }

    @Test
    void h5_changingThePasswordSignsOutEveryDevice() {
        Person student = newStudent(null);
        ApiClient otherDevice = anonymous.signIn(student.email(), PASSWORD);

        student.api().patch("/api/users/me/password",
                Map.of("currentPassword", PASSWORD, "newPassword", "Another-Passw0rd")).ok();

        refresh(student.api().refreshToken()).expect(401);
        refresh(otherDevice.refreshToken()).expect(401);
        student.api().get("/api/students/me").expect(401);
        otherDevice.get("/api/students/me").expect(401);
        login(student.email(), "Another-Passw0rd").expect(200);
    }

    @Test
    void h6_aDisabledAccountCannotUseItsTokens() {
        Person student = newStudent(null);
        User user = userRepository.findByEmail(student.email()).orElseThrow();
        user.setEnabled(false);
        userRepository.save(user);

        student.api().get("/api/students/me").expect(401);
        refresh(student.api().refreshToken()).expect(401);
        assertThat(login(student.email(), PASSWORD).status()).isEqualTo(401);
    }

    @Test
    void h7_repeatedWrongPasswordsAreThrottled() {
        String email = newStudent(null).email();

        for (int attempt = 0; attempt < 5; attempt++) {
            login(email, "wrong-password").expect(401);
        }
        ApiClient.Response blocked = login(email, "wrong-password").expect(429);

        assertThat(Long.parseLong(blocked.header("Retry-After"))).isPositive();
        // The right password is refused too, otherwise the limit would only hide wrong guesses.
        login(email, PASSWORD).expect(429);
    }

    @Test
    void h7_parallelGuessesCannotSlipPastTheLimit() {
        String email = newStudent(null).email();

        List<ApiClient.Response> responses = inParallel(20, i -> login(email, "wrong-password"));

        assertThat(count(responses, 401)).isEqualTo(5);
        assertThat(count(responses, 429)).isEqualTo(15);
    }

    @Test
    void h7_forgotPasswordIsThrottled() {
        Map<String, String> body = Map.of("email", newStudent(null).email());

        for (int attempt = 0; attempt < 3; attempt++) {
            anonymous.post("/api/auth/forgot-password", body).ok();
        }
        anonymous.post("/api/auth/forgot-password", body).expect(429);
    }

    @Test
    void m16_aTokenForAnAccountThatDoesNotExistIsSimplyUnauthorized() {
        User ghost = new User();
        ghost.setId(987654L);
        ghost.setEmail("ghost@test.invalid");
        ghost.setRole(Role.ADMIN);
        String token = jwtService.generateAccessToken(new UserPrincipal(ghost));

        anonymous.get("/api/students", Map.of("Authorization", "Bearer " + token)).expect(401);
    }

    @Test
    void m17_forgotPasswordAnswersTheSameWayWhetherOrNotTheAccountExists() {
        ApiClient.Response known = anonymous.post("/api/auth/forgot-password",
                Map.of("email", newStudent(null).email()));
        // The test mail server is unreachable, so this also shows a mail failure is not revealed.
        ApiClient.Response unknown = anonymous.post("/api/auth/forgot-password",
                Map.of("email", "nobody@test.invalid"));

        assertThat(known.status()).isEqualTo(unknown.status()).isEqualTo(200);
        assertThat(known.text()).isEqualTo(unknown.text());
    }
}
