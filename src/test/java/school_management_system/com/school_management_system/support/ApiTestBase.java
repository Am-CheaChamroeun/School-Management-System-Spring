package school_management_system.com.school_management_system.support;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;

/**
 * Builds the school each test needs through the public API. Every name carries a
 * random suffix, so tests share one database without seeing each other's rows.
 */
public abstract class ApiTestBase extends IntegrationTestBase {

    protected static final String PASSWORD = "TestOnly-Passw0rd";

    @LocalServerPort
    private int port;

    @Autowired
    protected StringRedisTemplate redis;

    protected ApiClient anonymous;
    protected ApiClient admin;

    @BeforeEach
    void signInAdmin() {
        // Database 15 belongs to the tests: clearing it resets rate-limit counters.
        redis.execute((RedisCallback<Void>) connection -> {
            connection.serverCommands().flushDb();
            return null;
        });
        anonymous = ApiClient.anonymous(port);
        admin = anonymous.signIn("admin@test.invalid", PASSWORD);
    }

    /** A person with an account: their record id, sign-in email and signed-in client. */
    protected record Person(long id, String email, ApiClient api) {
    }

    /** Runs the same call from many threads released together, and returns every response. */
    protected static List<ApiClient.Response> inParallel(int times, java.util.function.IntFunction<ApiClient.Response> call) {
        var pool = java.util.concurrent.Executors.newFixedThreadPool(times);
        try {
            var start = new java.util.concurrent.CountDownLatch(1);
            var futures = java.util.stream.IntStream.range(0, times)
                    .mapToObj(i -> pool.submit(() -> {
                        start.await();
                        return call.apply(i);
                    }))
                    .toList();
            start.countDown();
            List<ApiClient.Response> responses = new java.util.ArrayList<>();
            for (var future : futures) {
                responses.add(future.get());
            }
            return responses;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        } catch (java.util.concurrent.ExecutionException e) {
            throw new IllegalStateException(e);
        } finally {
            pool.shutdown();
        }
    }

    protected static long count(List<ApiClient.Response> responses, int status) {
        return responses.stream().filter(response -> response.status() == status).count();
    }

    protected static String unique(String prefix) {
        return prefix + "-" + UUID.randomUUID().toString().substring(0, 8);
    }

    protected Person newTeacher() {
        String email = unique("teacher") + "@test.invalid";
        long id = admin.post("/api/teachers",
                Map.of("firstName", "Test", "lastName", unique("Teacher"), "email", email)).id();
        admin.post("/api/users/teacher-accounts", Map.of("teacherId", id, "password", PASSWORD)).ok();
        return new Person(id, email, anonymous.signIn(email, PASSWORD));
    }

    protected Person newStudent(Long classRoomId) {
        String email = unique("student") + "@test.invalid";
        Map<String, Object> request = new java.util.HashMap<>(
                Map.of("firstName", "Test", "lastName", unique("Student"), "email", email));
        request.put("classRoomId", classRoomId);
        long id = admin.post("/api/students", request).id();
        admin.post("/api/users/student-accounts", Map.of("studentId", id, "password", PASSWORD)).ok();
        return new Person(id, email, anonymous.signIn(email, PASSWORD));
    }

    protected Person newGuardian(long... studentIds) {
        String email = unique("parent") + "@test.invalid";
        long id = admin.post("/api/guardians",
                Map.of("firstName", "Test", "lastName", unique("Parent"), "email", email)).id();
        if (studentIds.length > 0) {
            admin.put("/api/guardians/" + id + "/students",
                    Map.of("studentIds", java.util.Arrays.stream(studentIds).boxed().toList())).expect(200);
        }
        admin.post("/api/users/guardian-accounts", Map.of("guardianId", id, "password", PASSWORD)).ok();
        return new Person(id, email, anonymous.signIn(email, PASSWORD));
    }

    protected long newClassRoom(int gradeLevel, int capacity, Long homeroomTeacherId) {
        Map<String, Object> request = new java.util.HashMap<>(
                Map.of("name", unique("Room"), "gradeLevel", gradeLevel, "capacity", capacity));
        request.put("teacherId", homeroomTeacherId);
        return admin.post("/api/classrooms", request).id();
    }

    protected long newSubject(Person... qualifiedTeachers) {
        long id = admin.post("/api/subjects", Map.of("name", unique("Subject"), "code", unique("S"))).id();
        for (Person teacher : qualifiedTeachers) {
            admin.put("/api/teachers/" + teacher.id() + "/subjects", Map.of("subjectIds", List.of(id))).expect(200);
        }
        return id;
    }

    /** A term running from two months ago to two months ahead. */
    protected long newTerm() {
        return admin.post("/api/terms", Map.of(
                "name", unique("Term"),
                "startDate", LocalDate.now().minusDays(60).toString(),
                "endDate", LocalDate.now().plusDays(60).toString())).id();
    }

    protected long enroll(long studentId, long subjectId, long termId) {
        return admin.post("/api/enrollments", Map.of(
                "studentId", studentId, "subjectId", subjectId, "termId", termId,
                "enrolledDate", LocalDate.now().minusDays(30).toString(), "status", "ACTIVE")).id();
    }

    protected long newInvoice(long studentId, String amount) {
        return admin.post("/api/invoices", Map.of(
                "studentId", studentId, "description", unique("Fee"), "amount", amount,
                "dueDate", LocalDate.now().plusDays(30).toString())).id();
    }
}
