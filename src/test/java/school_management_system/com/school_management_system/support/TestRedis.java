package school_management_system.com.school_management_system.support;

import org.testcontainers.containers.GenericContainer;

/**
 * Redis for tests: a container by default, or the server named by
 * TEST_REDIS_HOST and TEST_REDIS_PORT. Tests use unique keys and database 15.
 */
public final class TestRedis {

    private static TestRedis shared;

    private final String host;
    private final int port;

    private TestRedis(String host, int port) {
        this.host = host;
        this.port = port;
    }

    @SuppressWarnings("resource") // The container lives until the test JVM exits.
    public static synchronized TestRedis shared() {
        if (shared == null) {
            String host = System.getenv("TEST_REDIS_HOST");
            if (host == null || host.isBlank()) {
                GenericContainer<?> container = new GenericContainer<>("redis:7-alpine").withExposedPorts(6379);
                container.start();
                shared = new TestRedis(container.getHost(), container.getMappedPort(6379));
            } else {
                shared = new TestRedis(host, Integer.parseInt(System.getenv().getOrDefault("TEST_REDIS_PORT", "6379")));
            }
        }
        return shared;
    }

    public String host() {
        return host;
    }

    public int port() {
        return port;
    }
}
