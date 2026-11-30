package school_management_system.com.school_management_system;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.Map;

import org.junit.jupiter.api.Test;

import school_management_system.com.school_management_system.support.ApiClient;
import school_management_system.com.school_management_system.support.ApiTestBase;

/** Oversized input gets a 400 that names the field, never a server error. */
class InputLimitsApiTest extends ApiTestBase {

    // bcrypt reads at most 72 bytes. A Khmer letter takes three.
    private static final String TOO_MANY_BYTES = "ក".repeat(25);

    @Test
    void aPasswordTooLongToHashIsRefusedEverywhereOneIsChosen() {
        long student = admin.post("/api/students", Map.of("firstName", "A", "lastName", "B",
                "email", unique("limit") + "@test.invalid")).id();

        assertNames(admin.post("/api/users/student-accounts",
                Map.of("studentId", student, "password", "a".repeat(73))), "password");
        assertNames(admin.post("/api/users/student-accounts",
                Map.of("studentId", student, "password", TOO_MANY_BYTES)), "password");
        Person person = newStudent(null);
        assertNames(person.api().patch("/api/users/me/password",
                Map.of("currentPassword", PASSWORD, "newPassword", TOO_MANY_BYTES)), "newPassword");
        assertNames(anonymous.post("/api/auth/reset-password",
                Map.of("token", "unused", "newPassword", TOO_MANY_BYTES)), "newPassword");
    }

    @Test
    void aVeryLongPasswordAttemptIsAnOrdinaryFailedSignIn() {
        Person person = newStudent(null);

        anonymous.post("/api/auth/login", Map.of("email", person.email(), "password", "a".repeat(500))).expect(401);
        person.api().patch("/api/users/me/password",
                Map.of("currentPassword", "a".repeat(500), "newPassword", PASSWORD)).expect(401);
    }

    @Test
    void textLongerThanItsColumnNamesTheField() {
        assertNames(admin.post("/api/guardians", Map.of("firstName", "a".repeat(101), "lastName", "B",
                "email", unique("limit") + "@test.invalid")), "firstName");
        assertNames(admin.post("/api/subjects", Map.of("name", "a".repeat(256), "code", unique("S"))), "name");
        assertNames(admin.post("/api/terms", Map.of("name", "a".repeat(101),
                "startDate", LocalDate.now().toString(),
                "endDate", LocalDate.now().plusDays(1).toString())), "name");
        assertNames(admin.post("/api/holidays", Map.of("name", "Day", "description", "a".repeat(501),
                "startDate", "2090-01-01", "endDate", "2090-01-01")), "description");
        Person student = newStudent(null);
        assertNames(student.api().post("/api/leave-requests", Map.of("reason", "a".repeat(501),
                "startDate", LocalDate.now().plusDays(1).toString(),
                "endDate", LocalDate.now().plusDays(1).toString())), "reason");
    }

    private static void assertNames(ApiClient.Response response, String field) {
        assertThat(response.expect(400).text()).contains("\"" + field + "\"");
    }
}
