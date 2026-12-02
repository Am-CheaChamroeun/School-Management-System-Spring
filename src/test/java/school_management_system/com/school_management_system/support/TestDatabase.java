package school_management_system.com.school_management_system.support;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.UUID;

import org.testcontainers.containers.PostgreSQLContainer;

/**
 * A throw-away PostgreSQL database for tests, never the developer's own data.
 *
 * <p>By default a PostgreSQL container is started (Docker required). Where
 * Docker is not available, set TEST_DB_URL (for example
 * {@code jdbc:postgresql://127.0.0.1:5432/postgres}) plus TEST_DB_USERNAME and
 * TEST_DB_PASSWORD: a new, uniquely named database is created on that server.
 */
public final class TestDatabase {

    private static TestDatabase shared;
    private static TestDatabase application;

    private final String url;
    private final String username;
    private final String password;

    private TestDatabase(String url, String username, String password) {
        this.url = url;
        this.username = username;
        this.password = password;
    }

    /** The database of the repository tests, whose changes are rolled back after each test. */
    public static synchronized TestDatabase shared() {
        if (shared == null) {
            shared = createNew();
        }
        return shared;
    }

    /**
     * The database of the whole-application tests. They commit their data, so it
     * is kept apart from the repository tests, which expect empty tables.
     */
    public static synchronized TestDatabase application() {
        if (application == null) {
            application = createNew();
        }
        return application;
    }

    /** A separate empty database, for tests that need to run migrations themselves. */
    @SuppressWarnings("resource") // The container lives until the test JVM exits.
    public static synchronized TestDatabase createNew() {
        String externalUrl = System.getenv("TEST_DB_URL");
        if (externalUrl == null || externalUrl.isBlank()) {
            PostgreSQLContainer<?> container = new PostgreSQLContainer<>("postgres:16-alpine");
            container.start();
            return new TestDatabase(container.getJdbcUrl(), container.getUsername(), container.getPassword());
        }
        String username = System.getenv().getOrDefault("TEST_DB_USERNAME", "postgres");
        String password = System.getenv().getOrDefault("TEST_DB_PASSWORD", "");
        String name = "sms_test_" + UUID.randomUUID().toString().replace("-", "");
        try (Connection connection = DriverManager.getConnection(externalUrl, username, password);
                Statement statement = connection.createStatement()) {
            statement.execute("CREATE DATABASE " + name);
        } catch (SQLException e) {
            throw new IllegalStateException("Could not create a test database on " + externalUrl, e);
        }
        String url = externalUrl.substring(0, externalUrl.lastIndexOf('/') + 1) + name;
        return new TestDatabase(url, username, password);
    }

    public String url() {
        return url;
    }

    public String username() {
        return username;
    }

    public String password() {
        return password;
    }
}
