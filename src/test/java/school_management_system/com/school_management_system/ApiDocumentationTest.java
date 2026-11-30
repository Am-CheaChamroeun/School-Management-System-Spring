package school_management_system.com.school_management_system;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import school_management_system.com.school_management_system.support.ApiTestBase;
import tools.jackson.databind.JsonNode;

class ApiDocumentationTest extends ApiTestBase {

    @Test
    void operationsSayWhoMayCallThemAndHowTheyFail() {
        JsonNode docs = anonymous.get("/v3/api-docs").expect(200).body();
        assertThat(docs.get("components").get("schemas").has("ErrorResponse")).isTrue();

        for (var path : docs.get("paths").properties()) {
            for (var operation : path.getValue().properties()) {
                assertThat(operation.getValue().path("description").asString(""))
                        .as("%s %s (run scripts/api_permissions.py)", operation.getKey(), path.getKey())
                        .contains("**Access:**");
            }
        }
        JsonNode login = docs.get("paths").get("/api/auth/login").get("post");
        assertThat(login.get("security")).isEmpty();
        assertThat(login.get("responses").has("429")).isTrue();
        JsonNode students = docs.get("paths").get("/api/students").get("post");
        assertThat(students.get("description").asString()).contains("ADMIN");
        assertThat(students.get("responses").has("403")).isTrue();
        assertThat(docs.get("paths").get("/api/students/{id}/transcript/pdf").get("get")
                .get("responses").get("200").get("content").has("application/pdf")).isTrue();
    }
}
