package school_management_system.com.school_management_system;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import school_management_system.com.school_management_system.notification.EmailService;
import school_management_system.com.school_management_system.support.ApiClient;
import school_management_system.com.school_management_system.support.ApiTestBase;
import tools.jackson.databind.JsonNode;

/** Administrator password reset, and what teachers and parents may reach. */
class AccountAndFamilyAccessApiTest extends ApiTestBase {

    @MockitoBean
    private EmailService mailServer;

    private long userIdOf(String email) {
        return admin.get("/api/users?email=" + email).ok().body().get("data").get(0).get("id").asLong();
    }

    @Test
    void anAdministratorResetEndsSessionsAndSendsAOneTimeToken() {
        Person teacher = newTeacher();
        String reset = "/api/users/" + userIdOf(teacher.email()) + "/password-reset";

        teacher.api().post(reset, null).expect(403);
        anonymous.post(reset, null).expect(401);
        admin.post(reset, null).expect(202);

        teacher.api().get("/api/teachers/me").expect(401);
        anonymous.post("/api/auth/refresh", Map.of("refreshToken", teacher.api().refreshToken())).expect(401);
        anonymous.post("/api/auth/login", Map.of("email", teacher.email(), "password", PASSWORD)).expect(401);

        ArgumentCaptor<String> body = ArgumentCaptor.forClass(String.class);
        verify(mailServer, timeout(5000)).send(eq(teacher.email()), anyString(), body.capture());
        Matcher token = Pattern.compile("[0-9a-f-]{36}").matcher(body.getValue());
        assertThat(token.find()).isTrue();
        Map<String, Object> choose = Map.of("token", token.group(), "newPassword", "Another-Passw0rd");
        anonymous.post("/api/auth/reset-password", choose).ok();
        anonymous.signIn(teacher.email(), "Another-Passw0rd");
        anonymous.post("/api/auth/reset-password", choose).expect(401);
    }

    @Test
    void aResetIsRefusedForYourselfSuspendedAndUnknownAccounts() {
        Person teacher = newTeacher();
        long account = userIdOf(teacher.email());
        admin.patch("/api/users/" + account + "/suspend", Map.of("reason", "On hold")).ok();

        admin.post("/api/users/" + account + "/password-reset", null).expect(409);
        admin.post("/api/users/" + userIdOf("admin@test.invalid") + "/password-reset", null).expect(409);
        admin.post("/api/users/999999999/password-reset", null).expect(404);
    }

    @Test
    void anUnlinkedParentLosesTheChildsExcusesAndRejectionsNeedAReason() {
        Person homeroom = newTeacher();
        Person child = newStudent(newClassRoom(6, 30, homeroom.id()));
        Person parent = newGuardian(child.id());
        long excuse = parent.api().post("/api/absence-excuses", Map.of("studentId", child.id(),
                "startDate", LocalDate.now().minusDays(1).toString(),
                "endDate", LocalDate.now().toString(), "reason", "Flu")).id();

        homeroom.api().patch("/api/absence-excuses/" + excuse + "/reject", Map.of()).expect(400);
        homeroom.api().patch("/api/absence-excuses/" + excuse + "/reject", Map.of("note", "No dates match"))
                .expect(200);
        assertThat(parent.api().get("/api/notifications?size=50").ok().text()).contains("No dates match");
        assertThat(parent.api().get("/api/absence-excuses/me").ok().body().get("data").size()).isEqualTo(1);

        admin.put("/api/guardians/" + parent.id() + "/students",
                Map.of("studentIds", List.of(newStudent(null).id()))).expect(200);

        assertThat(parent.api().get("/api/absence-excuses/me").ok().body().get("data").size()).isZero();
    }

    @Test
    void reportCardsAndClassPerformanceFollowTheRelationship() {
        Person homeroom = newTeacher();
        Person visitor = newTeacher();
        long classRoom = newClassRoom(6, 30, homeroom.id());
        Person child = newStudent(classRoom);
        Person stranger = newStudent(null);
        Person parent = newGuardian(child.id());
        long term = newTerm();
        enroll(child.id(), newSubject(homeroom), term);

        String card = "/api/students/" + child.id() + "/report-card?termId=" + term;
        parent.api().get(card).expect(200);
        parent.api().get("/api/students/" + stranger.id() + "/report-card?termId=" + term).expect(403);
        parent.api().get("/api/students/999999999/report-card?termId=" + term).expect(403);
        child.api().get(card).expect(403);

        String performance = "/api/reports/class-performance?classroomId=" + classRoom;
        homeroom.api().get(performance).expect(200);
        for (ApiClient outsider : List.of(visitor.api(), child.api(), parent.api())) {
            outsider.get(performance).expect(403);
        }
        JsonNode overview = parent.api().get("/api/dashboard").ok().body();
        assertThat(overview.get("students").size()).isEqualTo(1);
        assertThat(overview.get("students").get(0).get("studentId").asLong()).isEqualTo(child.id());
    }

    @Test
    void failedSignInsAreAuditedWithoutThePassword() {
        Person teacher = newTeacher();
        anonymous.post("/api/auth/login",
                Map.of("email", teacher.email(), "password", "Wrong-Secret-123")).expect(401);

        String entries = admin.get("/api/audit-log?size=100").ok().text();
        assertThat(entries).contains("/api/auth/login").doesNotContain("Wrong-Secret-123");
    }
}
