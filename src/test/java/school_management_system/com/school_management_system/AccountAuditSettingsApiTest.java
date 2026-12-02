package school_management_system.com.school_management_system;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

import java.time.Clock;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

import school_management_system.com.school_management_system.audit.AuditEntryRepository;
import school_management_system.com.school_management_system.audit.AuditRetention;

import school_management_system.com.school_management_system.support.ApiClient;
import school_management_system.com.school_management_system.support.ApiTestBase;
import tools.jackson.databind.JsonNode;

class AccountAuditSettingsApiTest extends ApiTestBase {

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private AuditEntryRepository auditEntries;

    @Autowired
    private TransactionTemplate transactions;

    private long userId(String email) {
        return jdbc.queryForObject("SELECT id FROM users WHERE email = ?", Long.class, email);
    }

    private int refreshStatus(ApiClient client) {
        return anonymous.post("/api/auth/refresh", Map.of("refreshToken", client.refreshToken())).status();
    }

    @Test
    void suspensionStopsSignInAndEndsSessionsUntilLifted() {
        Person teacher = newTeacher();
        long id = userId(teacher.email());

        teacher.api().patch("/api/users/" + id + "/suspend", Map.of("reason", "x")).expect(403);
        admin.patch("/api/users/" + id + "/suspend", Map.of("reason", " ")).expect(400);
        JsonNode suspended = admin.patch("/api/users/" + id + "/suspend", Map.of("reason", "Review")).ok().body();
        assertThat(suspended.get("enabled").asBoolean()).isFalse();

        teacher.api().get("/api/users/me/sessions").expect(401);
        assertThat(refreshStatus(teacher.api())).isEqualTo(401);
        anonymous.post("/api/auth/login", Map.of("email", teacher.email(), "password", PASSWORD)).expect(401);
        admin.patch("/api/users/" + id + "/suspend", Map.of("reason", "Again")).expect(409);
        assertThat(admin.get("/api/users?suspended=true&email=" + teacher.email()).ok().body()
                .get("data").size()).isEqualTo(1);

        admin.patch("/api/users/" + id + "/reactivate", Map.of()).ok();
        anonymous.signIn(teacher.email(), PASSWORD).get("/api/users/me/sessions").ok();
        admin.patch("/api/users/" + id + "/reactivate", Map.of()).expect(409);
    }

    @Test
    void anAdministratorCannotSuspendThemselves() {
        long id = userId("admin@test.invalid");
        admin.patch("/api/users/" + id + "/suspend", Map.of("reason", "Oops")).expect(409);
    }

    @Test
    void liftingASuspensionDoesNotReadmitAWithdrawnStudent() {
        Person student = newStudent(null);
        long id = userId(student.email());
        admin.patch("/api/users/" + id + "/suspend", Map.of("reason", "Review")).ok();
        jdbc.update("UPDATE students SET status = 'WITHDRAWN' WHERE id = ?", student.id());

        JsonNode account = admin.patch("/api/users/" + id + "/reactivate", Map.of()).ok().body();

        assertThat(account.get("enabled").asBoolean()).isFalse();
    }

    @Test
    void emailSearchTreatsWildcardsAsText() {
        assertThat(admin.get("/api/users?email=%25").ok().body().get("data").size()).isZero();
    }

    @Test
    void oneSessionPerSignInSurvivesRefreshAndCanBeEnded() {
        Person teacher = newTeacher();
        ApiClient first = teacher.api();
        ApiClient second = anonymous.signIn(teacher.email(), PASSWORD);

        JsonNode sessions = second.get("/api/users/me/sessions").ok().body();
        assertThat(sessions.size()).isEqualTo(2);
        String other = null;
        for (JsonNode session : sessions) {
            if (!session.get("current").asBoolean()) {
                other = session.get("id").asString();
            }
        }
        assertThat(other).isNotNull();

        // Refreshing replaces the token, not the session.
        JsonNode refreshed = anonymous
                .post("/api/auth/refresh", Map.of("refreshToken", first.refreshToken())).ok().body();
        assertThat(second.get("/api/users/me/sessions").ok().body().size()).isEqualTo(2);

        // Another user cannot end it.
        newTeacher().api().delete("/api/users/me/sessions/" + other).expect(404);
        second.delete("/api/users/me/sessions/" + other).ok();

        first.get("/api/users/me/sessions").expect(401);
        anonymous.post("/api/auth/refresh", Map.of("refreshToken", refreshed.get("refreshToken").asString()))
                .expect(401);
        assertThat(second.get("/api/users/me/sessions").ok().body().size()).isEqualTo(1);
    }

    @Test
    void signingOutStopsTheAccessTokenAndOthersCanBeEndedTogether() {
        Person teacher = newTeacher();
        ApiClient first = teacher.api();
        ApiClient second = anonymous.signIn(teacher.email(), PASSWORD);
        ApiClient third = anonymous.signIn(teacher.email(), PASSWORD);

        first.post("/api/auth/logout", Map.of("refreshToken", first.refreshToken())).ok();
        first.get("/api/users/me/sessions").expect(401);

        third.delete("/api/users/me/sessions").ok();
        second.get("/api/users/me/sessions").expect(401);
        assertThat(third.get("/api/users/me/sessions").ok().body().size()).isEqualTo(1);

        long id = userId(teacher.email());
        assertThat(admin.get("/api/users/" + id + "/sessions").ok().body().size()).isEqualTo(1);
        admin.delete("/api/users/" + id + "/sessions").ok();
        third.get("/api/users/me/sessions").expect(401);
        assertThat(refreshStatus(third)).isEqualTo(401);
    }

    @Test
    void changesAreAuditedWithoutBodies() {
        Person teacher = newTeacher();
        long id = userId(teacher.email());
        long adminId = userId("admin@test.invalid");
        admin.patch("/api/users/" + id + "/suspend", Map.of("reason", "Private reason")).ok();

        await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> {
            JsonNode entries = admin.get("/api/audit-log?actorUserId=" + adminId
                    + "&route=/api/users/%7BuserId%7D/suspend&method=patch").ok().body().get("data");
            assertThat(entries.size()).isPositive();
            JsonNode newest = entries.get(0);
            assertThat(newest.get("pathParameters").asString()).isEqualTo("{userId=" + id + "}");
            assertThat(newest.get("status").asInt()).isEqualTo(200);
            assertThat(newest.toString()).doesNotContain("Private reason");
        });
        // The sign-in is attributed to the person who signed in.
        await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM audit_log WHERE actor_user_id = ? AND route = '/api/auth/login'",
                Long.class, id)).isPositive());
        // Ordinary reads are not recorded; bulk downloads are.
        assertThat(jdbc.queryForObject("SELECT count(*) FROM audit_log WHERE method = 'GET'"
                + " AND route NOT LIKE '%export%'", Long.class)).isZero();
    }

    @Test
    void bulkDownloadsAreAuditedAndOnlyOldEntriesExpire() {
        long adminId = userId("admin@test.invalid");
        admin.get("/api/exports/students").expect(200);
        await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM audit_log WHERE actor_user_id = ? AND route = '/api/exports/students'",
                Long.class, adminId)).isPositive());

        jdbc.update("INSERT INTO audit_log (occurred_at, method, route, status)"
                + " VALUES (localtimestamp - interval '120 days', 'POST', '/old', 200)");
        String old = "SELECT count(*) FROM audit_log WHERE route = '/old'";
        new AuditRetention(auditEntries, Clock.systemDefaultZone(), 0).deleteExpired();
        assertThat(jdbc.queryForObject(old, Long.class)).isEqualTo(1);

        transactions.executeWithoutResult(
                status -> new AuditRetention(auditEntries, Clock.systemDefaultZone(), 90).deleteExpired());
        assertThat(jdbc.queryForObject(old, Long.class)).isZero();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM audit_log", Long.class)).isPositive();
        assertThatThrownBy(() -> new AuditRetention(auditEntries, Clock.systemDefaultZone(), 7))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void refusedChangesAreAuditedAndOnlyAdministratorsMayRead() {
        Person teacher = newTeacher();
        long id = userId(teacher.email());
        teacher.api().put("/api/school-settings", Map.of("schoolName", "Mine", "currency", "USD")).expect(403);

        await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM audit_log WHERE actor_user_id = ? AND status = 403", Long.class, id))
                .isPositive());
        teacher.api().get("/api/audit-log").expect(403);
        anonymous.get("/api/audit-log").expect(401);
    }

    @Test
    void schoolSettingsAreReadableByAllAndAppearOnDocuments() {
        Person student = newStudent(null);
        Map<String, Object> request = new HashMap<>();
        request.put("schoolName", "Riverside Demo School");
        request.put("currency", "usd");
        admin.put("/api/school-settings", request).expect(400);
        request.put("currency", "USD");
        student.api().put("/api/school-settings", request).expect(403);
        admin.put("/api/school-settings", request).ok();

        assertThat(student.api().get("/api/school-settings").ok().body().get("schoolName").asString())
                .isEqualTo("Riverside Demo School");
        assertThat(student.api().get("/api/students/" + student.id() + "/statement/pdf").ok().text())
                .startsWith("%PDF");
    }
}
