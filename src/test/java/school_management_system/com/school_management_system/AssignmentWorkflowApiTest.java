package school_management_system.com.school_management_system;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import school_management_system.com.school_management_system.support.ApiClient;
import school_management_system.com.school_management_system.support.ApiTestBase;
import tools.jackson.databind.JsonNode;

class AssignmentWorkflowApiTest extends ApiTestBase {

    private static final byte[] PDF = "%PDF-1.4 demo".getBytes(StandardCharsets.US_ASCII);

    @Autowired
    private JdbcTemplate jdbc;

    private Person teacher;
    private Person colleague;
    private Person student;
    private Person classmate;
    private Person parent;
    private long subject;

    @BeforeEach
    void school() {
        teacher = newTeacher();
        colleague = newTeacher();
        subject = newSubject(teacher, colleague);
        long room = newClassRoom(9, 30, teacher.id());
        long term = newTerm();
        student = newStudent(room);
        classmate = newStudent(room);
        enroll(student.id(), subject, term);
        enroll(classmate.id(), subject, term);
        parent = newGuardian(student.id());
    }

    private Map<String, Object> request(boolean draft, Integer maxScore, LocalDate due) {
        Map<String, Object> body = new HashMap<>(Map.of("subjectId", subject, "teacherId", teacher.id(),
                "title", unique("Essay"), "dueDate", due.toString(), "draft", draft));
        body.put("maxScore", maxScore);
        return body;
    }

    private long assignment(Integer maxScore) {
        return teacher.api().post("/api/assignments", request(false, maxScore, LocalDate.now().plusDays(7))).id();
    }

    private static String path(long assignment) {
        return "/api/assignments/" + assignment;
    }

    private long submit(Person who, long assignment, String content) {
        return who.api().post(path(assignment) + "/submissions", Map.of("content", content)).id();
    }

    private long notifications(Person who, String type) {
        return jdbc.queryForObject("""
                SELECT count(*) FROM in_app_notifications n JOIN users u ON u.id = n.recipient_id
                WHERE u.email = ? AND n.type = ?
                """, Long.class, who.email(), type);
    }

    @Test
    void aDraftIsInvisibleUntilPublishedAndPublishingNotifiesOnce() {
        long id = teacher.api()
                .post("/api/assignments", request(true, null, LocalDate.now().plusDays(7))).id();

        student.api().get(path(id)).expect(403);
        parent.api().get(path(id)).expect(403);
        colleague.api().get(path(id)).expect(403);
        student.api().post(path(id) + "/submissions", Map.of("content", "Early")).expect(404);
        assertThat(student.api().get("/api/assignments?size=100").ok().body().get("data").size()).isZero();
        assertThat(colleague.api().get("/api/assignments?size=100").ok().body().get("data").size()).isZero();
        assertThat(teacher.api().get("/api/assignments?size=100").ok().body().get("data").size()).isEqualTo(1);
        assertThat(notifications(student, "ASSIGNMENT_PUBLISHED")).isZero();

        colleague.api().patch(path(id) + "/publish", Map.of()).expect(403);
        assertThat(count(inParallel(4, i -> teacher.api().patch(path(id) + "/publish", Map.of())), 200))
                .isEqualTo(1);

        student.api().get(path(id)).ok();
        assertThat(student.api().get("/api/assignments?size=100").ok().body().get("data").size()).isEqualTo(1);
        assertThat(notifications(student, "ASSIGNMENT_PUBLISHED")).isEqualTo(1);
    }

    @Test
    void scoresStayWithinTheMaximumAndAreSeenOnlyByThoseEntitled() {
        long id = assignment(20);
        long submission = submit(student, id, "My answer");
        String one = path(id) + "/submissions/" + submission;

        student.api().put(one + "/review", Map.of("score", 20)).expect(403);
        teacher.api().put(one + "/review", Map.of("score", 21)).expect(400);
        teacher.api().put(one + "/review", Map.of("feedback", "No score")).expect(400);
        newTeacher().api().put(one + "/review", Map.of("score", 10)).expect(403);
        teacher.api().put(one + "/review", Map.of("score", 17.5, "feedback", "Good")).ok();

        JsonNode seen = parent.api().get(one).ok().body().get("submission");
        assertThat(seen.get("score").asDouble()).isEqualTo(17.5);
        assertThat(seen.get("reviewState").asString()).isEqualTo("GRADED");
        student.api().get(path(id) + "/submissions/mine").ok();
        classmate.api().get(one).expect(403);
        classmate.api().get(path(id) + "/submissions/mine").expect(404);
        classmate.api().get("/api/students/" + student.id() + "/submissions").expect(403);
        assertThat(parent.api().get("/api/students/" + student.id() + "/submissions").ok().body()
                .get("data").size()).isEqualTo(1);
        assertThat(notifications(student, "SUBMISSION_REVIEWED")).isEqualTo(1);

        // The maximum cannot be lowered below a score already given.
        teacher.api().put(path(id), request(false, 10, LocalDate.now().plusDays(7))).expect(409);
        // The same ID under another assignment is not found.
        teacher.api().get(path(assignment(20)) + "/submissions/" + submission).expect(404);
    }

    @Test
    void anotherAttemptIsPossibleOnlyWhenAskedForAndEarlierOnesAreKept() {
        long id = assignment(null);
        long submission = submit(student, id, "First");
        String one = path(id) + "/submissions/" + submission;

        student.api().post(path(id) + "/submissions", Map.of("content", "Second")).expect(409);
        teacher.api().patch(one + "/return", Map.of("feedback", " ")).expect(400);
        teacher.api().patch(one + "/return", Map.of("feedback", "Add sources",
                "resubmitBy", LocalDate.now().minusDays(1).toString())).expect(400);
        teacher.api().patch(one + "/return", Map.of("feedback", "Add sources",
                "resubmitBy", LocalDate.now().plusDays(3).toString())).ok();

        assertThat(count(inParallel(4, i -> student.api()
                .post(path(id) + "/submissions", Map.of("content", "Second"))), 200)).isEqualTo(1);

        JsonNode detail = teacher.api().get(one).ok().body();
        assertThat(detail.get("submission").get("attempt").asInt()).isEqualTo(2);
        assertThat(detail.get("submission").get("content").asString()).isEqualTo("Second");
        assertThat(detail.get("submission").get("reviewState").asString()).isEqualTo("SUBMITTED");
        assertThat(detail.get("previousAttempts").size()).isEqualTo(1);
        assertThat(detail.get("previousAttempts").get(0).get("content").asString()).isEqualTo("First");
        assertThat(detail.get("previousAttempts").get(0).get("feedback").asString()).isEqualTo("Add sources");
    }

    @Test
    void filesAreCheckedStoredUnderRandomNamesAndKeptPrivate() throws IOException {
        long id = assignment(null);
        teacher.api().upload(path(id) + "/attachments", "tool.exe", PDF).expect(400);
        teacher.api().upload(path(id) + "/attachments", "page.pdf", "<html>".getBytes()).expect(400);
        teacher.api().upload(path(id) + "/attachments", "empty.pdf", new byte[0]).expect(400);
        student.api().upload(path(id) + "/attachments", "task.pdf", PDF).expect(403);
        colleague.api().upload(path(id) + "/attachments", "task.pdf", PDF).expect(403);
        long file = teacher.api().upload(path(id) + "/attachments", "../../task.pdf", PDF).id();

        ApiClient.Response download = student.api().get(path(id) + "/attachments/" + file).expect(200);
        assertThat(download.text()).startsWith("%PDF");
        assertThat(download.header("Content-Disposition")).startsWith("attachment").doesNotContain("..");
        assertThat(download.header("X-Content-Type-Options")).isEqualTo("nosniff");
        newStudent(null).api().get(path(id) + "/attachments/" + file).expect(403);
        anonymous.get(path(id) + "/attachments/" + file).expect(401);

        String key = jdbc.queryForObject("SELECT storage_key FROM attachments WHERE id = ?", String.class, file);
        Path stored = Path.of("target/test-uploads", key);
        assertThat(key).matches("[0-9a-f]{32}");
        assertThat(stored).exists();
        teacher.api().delete(path(id) + "/attachments/" + file).ok();
        assertThat(Files.exists(stored)).isFalse();
    }

    @Test
    void tooLargeFilesAndTooManyFilesAreRefused() {
        long id = assignment(null);
        byte[] large = new byte[5 * 1024 * 1024 + 1];
        System.arraycopy(PDF, 0, large, 0, PDF.length);
        teacher.api().upload(path(id) + "/attachments", "large.pdf", large).expect(413);

        var responses = inParallel(8, i -> teacher.api().upload(path(id) + "/attachments", "n" + i + ".pdf", PDF));
        assertThat(count(responses, 200)).isEqualTo(5);
        assertThat(count(responses, 409)).isEqualTo(3);
    }

    @Test
    void submissionFilesBelongToTheOwnerAndFreezeOnceReviewed() {
        long id = assignment(null);
        long submission = submit(student, id, "See file");
        String one = path(id) + "/submissions/" + submission;
        classmate.api().upload(one + "/attachments", "mine.pdf", PDF).expect(403);
        long file = student.api().upload(one + "/attachments", "work.pdf", PDF).id();

        teacher.api().get(one + "/attachments/" + file).expect(200);
        parent.api().get(one + "/attachments/" + file).expect(200);
        classmate.api().get(one + "/attachments/" + file).expect(403);
        // A submission file cannot be fetched through the assignment's address.
        student.api().get(path(id) + "/attachments/" + file).expect(404);

        teacher.api().put(one + "/review", Map.of("feedback", "Done")).ok();
        student.api().delete(one + "/attachments/" + file).expect(409);
        student.api().upload(one + "/attachments", "later.pdf", PDF).expect(409);
        // Handed-in work protects the assignment from deletion, files included.
        admin.delete(path(id)).expect(409);
        teacher.api().get(one + "/attachments/" + file).expect(200);
    }

    @Test
    void aFileAddedAfterTheDeadlineMakesTheWorkLate() {
        long id = assignment(null);
        long submission = submit(student, id, "On time");
        jdbc.update("UPDATE assignments SET due_date = ? WHERE id = ?", LocalDate.now().minusDays(1), id);

        student.api().upload(path(id) + "/submissions/" + submission + "/attachments", "late.pdf", PDF).ok();

        assertThat(student.api().get(path(id) + "/submissions/mine").ok().body()
                .get("submission").get("status").asString()).isEqualTo("LATE");
    }

    @Test
    void deletingAnAssignmentWithoutWorkRemovesItsFiles() {
        long id = assignment(null);
        long file = teacher.api().upload(path(id) + "/attachments", "task.pdf", PDF).id();
        String key = jdbc.queryForObject("SELECT storage_key FROM attachments WHERE id = ?", String.class, file);

        admin.delete(path(id)).ok();

        assertThat(Path.of("target/test-uploads", key)).doesNotExist();
    }
}
