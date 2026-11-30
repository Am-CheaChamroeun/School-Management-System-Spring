package school_management_system.com.school_management_system;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import school_management_system.com.school_management_system.support.ApiTestBase;
import tools.jackson.databind.JsonNode;

class NotificationCalendarApiTest extends ApiTestBase {

    @Autowired
    private JdbcTemplate jdbc;

    private Person teacher;
    private Person student;
    private Person parent;
    private long subject;

    @BeforeEach
    void school() {
        teacher = newTeacher();
        subject = newSubject(teacher);
        long room = newClassRoom(10, 30, teacher.id());
        student = newStudent(room);
        enroll(student.id(), subject, newTerm());
        parent = newGuardian(student.id());
    }

    private long assignment(String due) {
        return teacher.api().post("/api/assignments", Map.of("subjectId", subject, "teacherId", teacher.id(),
                "title", unique("Task"), "dueDate", due)).id();
    }

    private long unread(Person who) {
        return who.api().get("/api/notifications/unread-count").ok().body().get("unread").asLong();
    }

    private static Map<String, Object> choice(String category, boolean inApp, boolean email) {
        return Map.of("category", category, "inApp", inApp, "email", email);
    }

    @Test
    void unreadNotificationsAreCountedListedAndClearedForTheirOwnerOnly() {
        assignment(LocalDate.now().plusDays(3).toString());
        assignment(LocalDate.now().plusDays(4).toString());
        Person other = newStudent(null);

        assertThat(unread(student)).isEqualTo(2);
        assertThat(student.api().get("/api/notifications/unread").ok().body().get("data").size()).isEqualTo(2);
        assertThat(other.api().patch("/api/notifications/read-all", Map.of()).ok().body()
                .get("markedRead").asInt()).isZero();
        assertThat(unread(student)).isEqualTo(2);

        assertThat(student.api().patch("/api/notifications/read-all", Map.of()).ok().body()
                .get("markedRead").asInt()).isEqualTo(2);
        assertThat(unread(student)).isZero();
        assertThat(student.api().get("/api/notifications?size=10").ok().body().get("data").size()).isEqualTo(2);
        anonymous.get("/api/notifications/unread-count").expect(401);
    }

    @Test
    void aMutedCategoryIsNotDeliveredAndOthersStillAre() {
        assertThat(student.api().get("/api/notification-preferences").ok().body().size()).isEqualTo(6);
        student.api().put("/api/notification-preferences", Map.of("preferences", List.of())).expect(400);
        student.api().put("/api/notification-preferences", Map.of("preferences", List.of(
                choice("ACADEMIC", false, true), choice("ACADEMIC", true, true)))).expect(400);
        student.api().put("/api/notification-preferences",
                Map.of("preferences", List.of(choice("ACADEMIC", false, false)))).ok();

        assignment(LocalDate.now().plusDays(3).toString());

        assertThat(unread(student)).isZero();
        // Someone else's choices are untouched.
        for (JsonNode item : parent.api().get("/api/notification-preferences").ok().body()) {
            assertThat(item.get("inApp").asBoolean()).isTrue();
        }
    }

    @Test
    void savingTheSameChoiceAtOnceSucceeds() {
        var responses = inParallel(6, i -> student.api().put("/api/notification-preferences",
                Map.of("preferences", List.of(choice("FINANCE", true, false)))));
        assertThat(count(responses, 200)).isEqualTo(6);
    }

    @Test
    void aGuardianWhoMutedFinanceEmailGetsNoReminderEmail() {
        parent.api().put("/api/notification-preferences",
                Map.of("preferences", List.of(choice("FINANCE", true, false)))).ok();
        admin.post("/api/invoices", Map.of("studentId", student.id(), "description", unique("Fee"),
                "amount", "40.00", "dueDate", LocalDate.now().plusDays(2).toString())).ok();

        admin.post("/api/finance/reminders/run", Map.of()).ok();

        assertThat(unread(parent)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM email_outbox WHERE recipient = ?", Long.class,
                parent.email())).isZero();
    }

    @Test
    void failedEmailCanBeSeenAndRetriedByAdministratorsOnly() {
        String address = unique("lost") + "@test.invalid";
        long id = jdbc.queryForObject("""
                INSERT INTO email_outbox (recipient, subject, body, status, attempts, next_attempt_at, created_at)
                VALUES (?, 'Subject', 'Private text', 'FAILED', 5, now(), now()) RETURNING id
                """, Long.class, address);

        teacher.api().get("/api/email-deliveries").expect(403);
        teacher.api().post("/api/email-deliveries/" + id + "/retry", Map.of()).expect(403);
        String listed = admin.get("/api/email-deliveries?status=FAILED&size=100").ok().text();
        assertThat(listed).contains(address).doesNotContain("Private text");

        var responses = inParallel(4, i -> admin.post("/api/email-deliveries/" + id + "/retry", Map.of()));
        assertThat(count(responses, 200)).isEqualTo(1);
        assertThat(count(responses, 409)).isEqualTo(3);
        assertThat(jdbc.queryForObject("SELECT status FROM email_outbox WHERE id = ?", String.class, id))
                .isEqualTo("PENDING");
    }

    @Test
    void theCalendarShowsEachPersonTheirOwnDeadlines() {
        // Far in the future, so the holiday cannot affect other tests.
        String holiday = unique("Holiday");
        admin.post("/api/holidays", Map.of("name", holiday, "startDate", "2090-03-05",
                "endDate", "2090-03-06")).ok();
        long task = assignment("2090-03-10");
        long invoice = admin.post("/api/invoices", Map.of("studentId", student.id(),
                "description", unique("Fee"), "amount", "25.00", "dueDate", "2090-03-12")).id();
        Person stranger = newStudent(null);
        String range = "/api/calendar?from=2090-03-01&to=2090-03-31";

        for (Person person : List.of(student, parent)) {
            List<String> entries = entries(person.api().get(range).ok().body());
            assertThat(entries).contains("ASSIGNMENT_DUE:" + task, "PAYMENT_DUE:" + invoice);
            assertThat(person.api().get(range).text()).contains(holiday);
        }
        assertThat(entries(stranger.api().get(range).ok().body()))
                .doesNotContain("ASSIGNMENT_DUE:" + task, "PAYMENT_DUE:" + invoice);
        assertThat(entries(teacher.api().get(range).ok().body()))
                .contains("ASSIGNMENT_DUE:" + task).doesNotContain("PAYMENT_DUE:" + invoice);
        assertThat(entries(student.api().get(range + "&types=PAYMENT_DUE").ok().body()))
                .containsExactly("PAYMENT_DUE:" + invoice);
        student.api().get("/api/calendar?from=2090-03-01&to=2090-04-01").expect(400);
        anonymous.get(range).expect(401);
    }

    private static List<String> entries(JsonNode events) {
        List<String> entries = new ArrayList<>();
        events.forEach(event -> entries.add(event.get("type").asString() + ":" + event.get("referenceId").asLong()));
        return entries;
    }

    @Test
    void eachRoleGetsItsOwnWaitingWork() {
        long task = assignment(LocalDate.now().plusDays(2).toString());
        newInvoice(student.id(), "60.00");

        JsonNode mine = student.api().get("/api/dashboard").ok().body();
        assertThat(mine.get("waiting").get("assignmentsDue").asInt()).isEqualTo(1);
        assertThat(mine.get("outstandingBalance").asDouble()).isEqualTo(60.0);
        assertThat(parent.api().get("/api/dashboard").ok().body().get("outstandingBalance").asDouble())
                .isEqualTo(60.0);

        student.api().post("/api/assignments/" + task + "/submissions", Map.of("content", "Done")).ok();
        assertThat(student.api().get("/api/dashboard").ok().body()
                .get("waiting").get("assignmentsDue").asInt()).isZero();
        JsonNode theirs = teacher.api().get("/api/dashboard").ok().body();
        assertThat(theirs.get("waiting").get("submissionsToReview").asInt()).isEqualTo(1);
        assertThat(theirs.get("outstandingBalance").isNull()).isTrue();

        JsonNode office = admin.get("/api/dashboard").ok().body();
        assertThat(office.get("waiting").has("failedEmails")).isTrue();
        assertThat(office.get("outstandingBalance").asDouble()).isGreaterThanOrEqualTo(60.0);
        assertThat(newGuardian().api().get("/api/dashboard").ok().body()
                .get("outstandingBalance").asDouble()).isZero();
        anonymous.get("/api/dashboard").expect(401);
    }
}
