package school_management_system.com.school_management_system;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import school_management_system.com.school_management_system.support.ApiClient;
import school_management_system.com.school_management_system.support.ApiTestBase;
import tools.jackson.databind.JsonNode;

/** Assignment to gradebook to approval, then an appeal and its correction. */
class GradebookAndAppealApiTest extends ApiTestBase {

    private final String today = LocalDate.now().toString();

    private Person teacher;
    private Person otherTeacher;
    private Person student;
    private Person idle;
    private Person parent;
    private long enrollment;
    private long assignment;

    @BeforeEach
    void school() {
        teacher = newTeacher();
        otherTeacher = newTeacher();
        long subject = newSubject(teacher, otherTeacher);
        long classRoom = newClassRoom(7, 30, teacher.id());
        long term = newTerm();
        student = newStudent(classRoom);
        idle = newStudent(classRoom);
        parent = newGuardian(student.id());
        enrollment = enroll(student.id(), subject, term);
        enroll(idle.id(), subject, term);
        assignment = teacher.api().post("/api/assignments", Map.of("subjectId", subject,
                "teacherId", teacher.id(), "title", "Essay", "dueDate", today, "maxScore", 40)).id();
    }

    private long submitAndMark(int score) {
        long submission = student.api().post("/api/assignments/" + assignment + "/submissions",
                Map.of("content", "My work")).id();
        mark(submission, score);
        return submission;
    }

    private void mark(long submission, int score) {
        teacher.api().put("/api/assignments/" + assignment + "/submissions/" + submission + "/review",
                Map.of("score", score, "feedback", "Seen")).ok();
    }

    private JsonNode send(ApiClient who) {
        return who.post("/api/assignments/" + assignment + "/gradebook", null).expect(200).body();
    }

    private JsonNode familyGrades() {
        return student.api().get("/api/grades").ok().body().get("data");
    }

    @Test
    void marksReachTheGradebookAsDraftsAndNeverDuplicate() {
        submitAndMark(30);

        JsonNode first = send(teacher.api());
        assertThat(first.get("created").asInt()).isEqualTo(1);
        // Hidden from the family until an administrator publishes it.
        assertThat(familyGrades().size()).isZero();
        JsonNode second = send(teacher.api());
        assertThat(second.get("created").asInt()).isZero();
        assertThat(second.get("unchanged").asInt()).isEqualTo(1);

        assertThat(teacher.api().get("/api/dashboard").ok().body().get("waiting")
                .get("gradesToSubmit").asLong()).isEqualTo(1);
        JsonNode drafts = teacher.api().get("/api/grades?status=DRAFT").ok().body().get("data");
        assertThat(drafts.size()).isEqualTo(1);
        assertThat(drafts.get(0).get("score").asInt()).isEqualTo(75);
        assertThat(drafts.get(0).get("examType").asString()).isEqualTo("ASSIGNMENT");
    }

    @Test
    void aChangedMarkUpdatesTheDraftButNeverAPublishedOrLockedGrade() {
        long submission = submitAndMark(30);
        send(teacher.api());
        long grade = teacher.api().get("/api/grades?status=DRAFT").ok().body().get("data").get(0).get("id").asLong();

        mark(submission, 34);
        assertThat(send(teacher.api()).get("updated").asInt()).isEqualTo(1);
        assertThat(admin.get("/api/grades/" + grade).ok().body().get("score").asInt()).isEqualTo(85);

        admin.post("/api/grades/publish", Map.of("gradeIds", List.of(grade))).ok();
        mark(submission, 10);
        JsonNode published = send(teacher.api());
        assertThat(published.get("updated").asInt()).isZero();
        assertThat(published.get("skipped").get(0).get("reason").asString()).contains("PUBLISHED");

        admin.post("/api/grades/lock", Map.of("gradeIds", List.of(grade))).ok();
        assertThat(send(admin).get("skipped").get(0).get("reason").asString()).contains("LOCKED");
        assertThat(admin.get("/api/grades/" + grade).ok().body().get("score").asInt()).isEqualTo(85);
        assertThat(admin.get("/api/grades/" + grade + "/history").ok().body().size()).isEqualTo(4);
        // Other tests change the shared grading scale, which a locked grade would block.
        admin.post("/api/grades/unlock", Map.of("gradeIds", List.of(grade), "reason", "Test finished")).ok();
    }

    @Test
    void sendingTogetherMakesOneGradeAndOnlyTheAuthorMaySend() {
        submitAndMark(20);
        String path = "/api/assignments/" + assignment + "/gradebook";
        otherTeacher.api().post(path, null).expect(403);
        student.api().post(path, null).expect(403);
        parent.api().post(path, null).expect(403);

        var responses = inParallel(4, i -> teacher.api().post(path, null));

        assertThat(count(responses, 200)).isEqualTo(4);
        assertThat(responses.stream().mapToInt(r -> r.body().get("created").asInt()).sum()).isEqualTo(1);
    }

    @Test
    void anExistingGradeForTheSameDayIsReportedNotOverwritten() {
        teacher.api().post("/api/grades", Map.of("enrollmentId", enrollment, "examType", "ASSIGNMENT",
                "score", 50, "examDate", today)).ok();
        submitAndMark(40);

        JsonNode result = send(teacher.api());

        assertThat(result.get("created").asInt()).isZero();
        assertThat(result.get("skipped").get(0).get("reason").asString()).contains("already exists");
    }

    @Test
    void familiesSeeProgressAndTeachersSeeWhoIsMissing() {
        String progress = "/api/students/" + student.id() + "/assignments";
        assertThat(student.api().get(progress).ok().body().get("data").get(0).get("state").asString())
                .isEqualTo("NOT_SUBMITTED");
        JsonNode missing = teacher.api().get("/api/assignments/" + assignment + "/missing").ok().body();
        assertThat(missing.size()).isEqualTo(2);

        submitAndMark(32);

        JsonNode row = parent.api().get(progress).ok().body().get("data").get(0);
        assertThat(row.get("state").asString()).isEqualTo("GRADED");
        assertThat(row.get("score").asDouble()).isEqualTo(32.0);
        missing = teacher.api().get("/api/assignments/" + assignment + "/missing").ok().body();
        assertThat(missing.size()).isEqualTo(1);
        assertThat(missing.get(0).get("student").get("id").asLong()).isEqualTo(idle.id());

        idle.api().get(progress).expect(403);
        parent.api().get("/api/students/" + idle.id() + "/assignments").expect(403);
        teacher.api().get(progress).expect(403);
        student.api().get("/api/assignments/" + assignment + "/missing").expect(403);
        // A colleague with none of these classes sees no names.
        assertThat(otherTeacher.api().get("/api/assignments/" + assignment + "/missing").ok().body().size())
                .isZero();
    }

    @Test
    void anAppealIsDecidedWithAReasonAndLeavesTheGradeToTheWorkflow() {
        long grade = teacher.api().post("/api/grades", Map.of("enrollmentId", enrollment, "examType", "QUIZ",
                "score", 55, "examDate", today)).id();
        Map<String, Object> request = Map.of("gradeId", grade, "reason", "Question 3 was not counted");

        idle.api().post("/api/grade-appeals", request).expect(404);
        parent.api().post("/api/grade-appeals", request).expect(403);
        teacher.api().post("/api/grade-appeals", request).expect(403);
        var responses = inParallel(4, i -> student.api().post("/api/grade-appeals", request));
        assertThat(count(responses, 201)).isEqualTo(1);
        assertThat(count(responses, 409)).isEqualTo(3);
        long appeal = student.api().get("/api/grade-appeals").ok().body().get("data").get(0).get("id").asLong();

        assertThat(parent.api().get("/api/grade-appeals").ok().body().get("data").size()).isEqualTo(1);
        assertThat(idle.api().get("/api/grade-appeals").ok().body().get("data").size()).isZero();
        assertThat(teacher.api().get("/api/grade-appeals").ok().body().get("data").size()).isEqualTo(1);
        assertThat(otherTeacher.api().get("/api/grade-appeals").ok().body().get("data").size()).isZero();
        String path = "/api/grade-appeals/" + appeal;
        Map<String, Object> note = Map.of("note", "You are right");
        student.api().patch(path + "/accept", note).expect(403);
        parent.api().patch(path + "/accept", note).expect(403);
        otherTeacher.api().patch(path + "/accept", note).expect(403);
        idle.api().patch(path + "/withdraw", null).expect(404);
        teacher.api().patch(path + "/accept", Map.of()).expect(400);

        teacher.api().patch(path + "/accept", note).expect(200);

        teacher.api().patch(path + "/reject", note).expect(409);
        student.api().patch(path + "/withdraw", null).expect(409);
        assertThat(student.api().get("/api/notifications?size=50").ok().text()).contains("You are right");
        assertThat(admin.get("/api/grades/" + grade).ok().body().get("score").asInt()).isEqualTo(55);

        // The correction goes through the usual return and publish steps.
        admin.post("/api/grades/return", Map.of("gradeIds", List.of(grade), "reason", "Appeal accepted")).ok();
        assertThat(teacher.api().get("/api/notifications?size=50").ok().text()).contains("Appeal accepted");
    }

    @Test
    void unpublishedGradesCannotBeAppealed() {
        long draft = teacher.api().post("/api/grades", Map.of("enrollmentId", enrollment, "examType", "QUIZ",
                "score", 55, "examDate", today, "draft", true)).id();

        student.api().post("/api/grade-appeals", Map.of("gradeId", draft, "reason", "Why?")).expect(404);
    }
}
