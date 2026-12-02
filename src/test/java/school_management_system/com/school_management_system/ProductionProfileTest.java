package school_management_system.com.school_management_system;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

import school_management_system.com.school_management_system.support.ApiClient;
import school_management_system.com.school_management_system.support.IntegrationTestBase;

/** Regression test for audit finding L2: the production profile starts and keeps API documentation private. */
@ActiveProfiles({"test", "prod"})
// Stand-ins for the environment variables a real deployment provides.
@TestPropertySource(properties = {
        "JWT_SECRET=test-only-signing-secret-for-the-production-profile-check",
        "MAIL_HOST=127.0.0.1",
        "MAIL_PORT=1",
        "logging.structured.format.console="
})
class ProductionProfileTest extends IntegrationTestBase {

    @LocalServerPort
    private int port;

    @Test
    void apiDocumentationIsNotPublished() {
        ApiClient anonymous = ApiClient.anonymous(port);

        anonymous.get("/v3/api-docs").expect(404);
        anonymous.get("/swagger-ui/index.html").expect(404);
        anonymous.get("/api/students").expect(401);
    }
}
