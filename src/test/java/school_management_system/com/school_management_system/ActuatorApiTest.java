package school_management_system.com.school_management_system;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

import school_management_system.com.school_management_system.support.ApiTestBase;
import tools.jackson.databind.JsonNode;

class ActuatorApiTest extends ApiTestBase {

    @Test
    void probesArePublicAndSayNothingButTheStatus() {
        for (String path : List.of("/actuator/health", "/actuator/health/liveness", "/actuator/health/readiness")) {
            JsonNode body = anonymous.get(path).expect(200).body();
            assertThat(body.get("status").asString()).isEqualTo("UP");
            assertThat(body.has("components")).as(path).isFalse();
        }
    }

    @Test
    void administratorsSeeTheDatabaseRedisAndMetrics() {
        JsonNode health = admin.get("/actuator/health").ok().body();
        assertThat(health.get("components").get("db").get("status").asString()).isEqualTo("UP");
        assertThat(health.get("components").get("redis").get("status").asString()).isEqualTo("UP");
        assertThat(admin.get("/actuator/metrics").ok().body().get("names")).isNotEmpty();
    }

    @Test
    void everythingElseIsClosed() {
        Person teacher = newTeacher();
        anonymous.get("/actuator/metrics").expect(401);
        anonymous.get("/actuator/env").expect(401);
        teacher.api().get("/actuator/metrics").expect(403);
        assertThat(teacher.api().get("/actuator/health").ok().body().has("components")).isFalse();
        // Not exposed at all, even to an administrator.
        for (String path : List.of("/actuator/env", "/actuator/configprops", "/actuator/heapdump")) {
            admin.get(path).expect(404);
        }
    }
}
