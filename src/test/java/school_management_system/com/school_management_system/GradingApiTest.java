package school_management_system.com.school_management_system;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import school_management_system.com.school_management_system.support.ApiClient;
import school_management_system.com.school_management_system.support.ApiTestBase;
import tools.jackson.databind.JsonNode;

import static org.assertj.core.api.Assertions.assertThat;

/** Grade review, correction history, weights, scales and transcripts. */
class GradingApiTest extends ApiTestBase {

    @Test
    void familiesSeeAGradeOnlyAfterItIsPublished() {
        Course course = newCourse(newTerm());
        Person parent = newGuardian(course.student().id());
        long gradeId = course.teacher().api()
                .post("/api/grades", grade(course.enrollment(), "QUIZ", 70, true)).id();

        course.student().api().get("/api/grades/" + gradeId).expect(404);
        parent.api().get("/api/grades/" + gradeId).expect(404);
        assertThat(total(course.student().api().get("/api/grades"))).isZero();
        assertThat(total(parent.api().get("/api/grades?status=DRAFT"))).isZero();
        assertThat(course.student().api().get("/api/students/me").ok().body().get("recentGrades")).isEmpty();
        assertThat(subject(course.student().api().get("/api/students/me/transcript"), 0, 0).get("score").isNull())
                .isTrue();
        assertThat(total(course.teacher().api().get("/api/grades?status=DRAFT"))).isEqualTo(1);

        course.teacher().api().post("/api/grades/publish", ids(null, gradeId)).expect(403);
        course.teacher().api().post("/api/grades/submit", ids(null, gradeId)).expect(200);
        course.teacher().api().put("/api/grades/" + gradeId, grade(course.enrollment(), "QUIZ", 75, false))
                .expect(409);
        admin.post("/api/grades/return", ids(null, gradeId)).expect(400);
        admin.post("/api/grades/return", ids("Check question 3", gradeId)).expect(200);
        course.teacher().api().put("/api/grades/" + gradeId, grade(course.enrollment(), "QUIZ", 75, false))
                .expect(200);
        course.teacher().api().post("/api/grades/submit", ids(null, gradeId)).expect(200);
        admin.post("/api/grades/publish", ids(null, gradeId)).expect(200);

        JsonNode seen = course.student().api().get("/api/grades/" + gradeId).ok().body();
        assertThat(seen.get("score").asInt()).isEqualTo(75);
        assertThat(seen.get("letterGrade").asString()).isEqualTo("C");
        assertThat(seen.get("status").asString()).isEqualTo("PUBLISHED");
        assertThat(total(parent.api().get("/api/grades"))).isEqualTo(1);
    }

    @Test
    void publishedGradesChangeOnlyWithAReasonAndKeepTheirHistory() {
        Course course = newCourse(newTerm());
        long gradeId = course.teacher().api()
                .post("/api/grades", grade(course.enrollment(), "MIDTERM", 55, false)).id();
        Map<String, Object> correction = new java.util.HashMap<>(grade(course.enrollment(), "MIDTERM", 65, false));

        course.teacher().api().put("/api/grades/" + gradeId, correction).expect(400);
        correction.put("reason", "Added up wrongly");
        course.teacher().api().put("/api/grades/" + gradeId, correction).expect(200);
        admin.delete("/api/grades/" + gradeId).expect(409);

        admin.post("/api/grades/lock", ids(null, gradeId)).expect(200);
        correction.put("score", 99);
        admin.put("/api/grades/" + gradeId, correction).expect(409);
        admin.post("/api/grades/return", ids("Late change", gradeId)).expect(409);
        admin.post("/api/grades/unlock", ids(null, gradeId)).expect(400);
        admin.post("/api/grades/unlock", ids("Appeal upheld", gradeId)).expect(200);
        admin.post("/api/grades/return", ids("Re-mark", gradeId)).expect(200);
        admin.delete("/api/grades/" + gradeId).expect(200);

        JsonNode history = admin.get("/api/grades/" + gradeId + "/history").ok().body();
        assertThat(history.valueStream().map(entry -> entry.get("action").asString()))
                .containsExactly("CREATED", "CORRECTED", "LOCKED", "UNLOCKED", "RETURNED", "DELETED");
        assertThat(history.get(1).get("oldScore").asInt()).isEqualTo(55);
        assertThat(history.get(1).get("newScore").asInt()).isEqualTo(65);
        assertThat(history.get(1).get("reason").asString()).isEqualTo("Added up wrongly");
        course.student().api().get("/api/grades/" + gradeId + "/history").expect(403);
        course.teacher().api().get("/api/grades/" + gradeId + "/history").expect(404);
    }

    @Test
    void anotherTeacherCannotSubmitOrReadTheHistory() {
        Course course = newCourse(newTerm());
        Person outsider = newTeacher();
        long gradeId = course.teacher().api()
                .post("/api/grades", grade(course.enrollment(), "QUIZ", 70, true)).id();

        outsider.api().post("/api/grades/submit", ids(null, gradeId)).expect(403);
        outsider.api().get("/api/grades/" + gradeId + "/history").expect(403);
        outsider.api().get("/api/students/" + course.student().id() + "/transcript").expect(403);
    }

    @Test
    void publishingTwiceAtOncePublishesOnce() {
        Course course = newCourse(newTerm());
        long first = course.teacher().api()
                .post("/api/grades", grade(course.enrollment(), "QUIZ", 70, true)).id();
        long second = course.teacher().api()
                .post("/api/grades", grade(course.enrollment(), "MIDTERM", 80, true)).id();

        List<ApiClient.Response> responses = inParallel(6,
                i -> admin.post("/api/grades/publish", i % 2 == 0 ? ids(null, first, second) : ids(null, second, first)));

        assertThat(count(responses, 200)).isEqualTo(1);
        assertThat(count(responses, 409)).isEqualTo(5);
        assertThat(admin.get("/api/grades/" + first + "/history").ok().body().valueStream()
                .filter(entry -> entry.get("action").asString().equals("PUBLISHED"))).hasSize(1);
    }

    @Test
    void transcriptAppliesWeightsAndCredits() {
        long term = newTerm();
        Person teacher = newTeacher();
        Person student = newStudent(newClassRoom(5, 10, teacher.id()));
        long maths = newCreditSubject(3, teacher);
        long art = newCreditSubject(1, teacher);
        long mathsEnrollment = enroll(student.id(), maths, term);
        long artEnrollment = enroll(student.id(), art, term);
        admin.post("/api/grades", grade(mathsEnrollment, "MIDTERM", 70, false)).ok();
        admin.post("/api/grades", grade(artEnrollment, "QUIZ", 75, false)).ok();
        String weights = "/api/terms/" + term + "/assessment-weights";

        admin.put(weights, Map.of("weights", List.of(weight("MIDTERM", 40), weight("FINAL", 50)))).expect(400);
        admin.put(weights, Map.of("weights", List.of(weight("MIDTERM", 50), weight("MIDTERM", 50)))).expect(400);
        teacher.api().put(weights, Map.of("weights", List.of(weight("FINAL", 100)))).expect(403);
        admin.put(weights, Map.of("subjectId", maths,
                "weights", List.of(weight("MIDTERM", 40), weight("FINAL", 60)))).expect(200);

        JsonNode partial = student.api().get("/api/students/me/transcript").ok().body();
        assertThat(partial.get("terms").get(0).get("subjects").valueStream()
                .filter(subject -> subject.get("subjectId").asLong() == maths)
                .findFirst().orElseThrow().get("complete").asBoolean()).isFalse();

        admin.post("/api/grades", grade(mathsEnrollment, "FINAL", 95, false)).ok();
        // Maths: 70 x 40% + 95 x 60% = 85 (B, 3.0), three credits. Art: 75 (C, 2.0), one credit.
        JsonNode transcript = admin.get("/api/students/" + student.id() + "/transcript").ok().body();
        JsonNode termResult = transcript.get("terms").get(0);
        JsonNode mathsResult = termResult.get("subjects").valueStream()
                .filter(subject -> subject.get("subjectId").asLong() == maths).findFirst().orElseThrow();
        assertThat(mathsResult.get("score").asDouble()).isEqualTo(85.0);
        assertThat(mathsResult.get("letterGrade").asString()).isEqualTo("B");
        assertThat(termResult.get("gpa").asDouble()).isEqualTo(2.75);
        assertThat(transcript.get("cumulativeGpa").asDouble()).isEqualTo(2.75);
        assertThat(transcript.get("totalCredits").asInt()).isEqualTo(4);
        teacher.api().get("/api/students/" + student.id() + "/transcript").expect(200);
        newStudent(null).api().get("/api/students/" + student.id() + "/transcript").expect(403);
        student.api().get("/api/students/me/transcript/pdf").expect(200);
        admin.get("/api/students/" + student.id() + "/report-card?termId=" + term).expect(200);
    }

    @Test
    void unpublishedGradesBlockClosureAndClosedYearsKeepTheirScale() {
        long year = admin.post("/api/academic-years", Map.of("name", unique("Year"),
                "startDate", "1971-01-01", "endDate", "1971-12-31")).id();
        long pastTerm = admin.post("/api/terms", Map.of("name", unique("Term"),
                "startDate", "1971-01-10", "endDate", "1971-06-10")).id();
        admin.put("/api/academic-years/" + year + "/terms/" + pastTerm, null).expect(200);
        admin.patch("/api/academic-years/" + year + "/activate", null).expect(200);
        Course old = newCourse(pastTerm);
        long draft = admin.post("/api/grades", Map.of("enrollmentId", old.enrollment(), "examType", "FINAL",
                "score", 85, "examDate", "1971-05-01", "draft", true)).id();

        admin.patch("/api/academic-years/" + year + "/close", null).expect(409);
        assertThat(admin.get("/api/academic-years/" + year + "/closure-check").ok().body()
                .get("blockers").toString()).contains("not published");
        admin.post("/api/grades/publish", ids(null, draft)).expect(200);
        admin.patch("/api/academic-years/" + year + "/close", null).expect(200);
        admin.post("/api/grades/return", ids("Too late", draft)).expect(409);

        admin.put("/api/grading-scales/default", scale(band("A", 90, 4), band("F", 10, 0))).expect(400);
        try {
            admin.put("/api/grading-scales/default", scale(band("P", 50, 4), band("N", 0, 0))).expect(200);
            Course current = newCourse(newTerm());
            long newGrade = admin.post("/api/grades", grade(current.enrollment(), "QUIZ", 85, false)).id();

            assertThat(admin.get("/api/grades/" + newGrade).ok().body().get("letterGrade").asString())
                    .isEqualTo("P");
            assertThat(admin.get("/api/grades/" + draft).ok().body().get("letterGrade").asString())
                    .isEqualTo("B");
            assertThat(subject(old.student().api().get("/api/students/me/transcript"), 0, 0)
                    .get("letterGrade").asString()).isEqualTo("B");
            admin.put("/api/grading-scales/academic-years/" + year, scale(band("Z", 0, 0))).expect(409);
        } finally {
            admin.put("/api/grading-scales/default", scale(band("A", 90, 4), band("B", 80, 3),
                    band("C", 70, 2), band("D", 60, 1), band("F", 0, 0))).expect(200);
        }
    }

    private record Course(Person teacher, Person student, long enrollment) {
    }

    private Course newCourse(long term) {
        Person teacher = newTeacher();
        Person student = newStudent(newClassRoom(5, 10, teacher.id()));
        return new Course(teacher, student, enroll(student.id(), newSubject(teacher), term));
    }

    private long newCreditSubject(int credits, Person teacher) {
        long id = admin.post("/api/subjects",
                Map.of("name", unique("Subject"), "code", unique("S"), "credits", credits)).id();
        // The endpoint replaces the teacher's subjects, so send every one they teach.
        List<Long> subjects = new java.util.ArrayList<>(admin.get("/api/teachers/" + teacher.id()).ok().body()
                .get("subjects").valueStream().map(subject -> subject.get("id").asLong()).toList());
        subjects.add(id);
        admin.put("/api/teachers/" + teacher.id() + "/subjects", Map.of("subjectIds", subjects)).expect(200);
        return id;
    }

    private static Map<String, Object> grade(long enrollment, String examType, int score, boolean draft) {
        return Map.of("enrollmentId", enrollment, "examType", examType, "score", score,
                "examDate", LocalDate.now().minusDays(5).toString(), "draft", draft);
    }

    private static Map<String, Object> ids(String reason, long... gradeIds) {
        Map<String, Object> request = new java.util.HashMap<>();
        request.put("gradeIds", java.util.Arrays.stream(gradeIds).boxed().toList());
        request.put("reason", reason);
        return request;
    }

    private static Map<String, Object> weight(String examType, int weight) {
        return Map.of("examType", examType, "weight", weight);
    }

    private static Map<String, Object> band(String letter, int minScore, int points) {
        return Map.of("letter", letter, "minScore", minScore, "gradePoint", points);
    }

    @SafeVarargs
    private static Map<String, Object> scale(Map<String, Object>... bands) {
        return Map.of("name", "Scale", "bands", List.of(bands));
    }

    private static long total(ApiClient.Response response) {
        return response.ok().body().get("metadata").get("totalElements").asLong();
    }

    private static JsonNode subject(ApiClient.Response response, int term, int subject) {
        return response.ok().body().get("terms").get(term).get("subjects").get(subject);
    }
}
