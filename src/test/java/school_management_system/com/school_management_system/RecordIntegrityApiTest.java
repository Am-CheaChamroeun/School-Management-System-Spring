package school_management_system.com.school_management_system;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import school_management_system.com.school_management_system.support.ApiTestBase;
import tools.jackson.databind.JsonNode;

import static org.assertj.core.api.Assertions.assertThat;

/** Published results stay as they were when the school's setup changes later. */
class RecordIntegrityApiTest extends ApiTestBase {

    @Test
    void editingASubjectDoesNotRewriteTranscripts() {
        long term = newTerm();
        Person teacher = newTeacher();
        Person student = newStudent(newClassRoom(5, 10, teacher.id()));
        String name = unique("Maths");
        String code = unique("M");
        long maths = admin.post("/api/subjects", Map.of("name", name, "code", code, "credits", 3)).id();
        String artName = unique("Art");
        long art = admin.post("/api/subjects", Map.of("name", artName, "code", unique("A"), "credits", 1)).id();
        admin.post("/api/grades", grade(enroll(student.id(), maths, term), 95)).ok();
        admin.post("/api/grades", grade(enroll(student.id(), art, term), 65)).ok();
        String path = "/api/students/" + student.id() + "/transcript";
        JsonNode before = admin.get(path).ok().body();

        admin.put("/api/subjects/" + maths, Map.of("name", unique("Renamed"), "code", unique("N"), "credits", 10))
                .expect(200);

        JsonNode after = admin.get(path).ok().body();
        assertThat(after).isEqualTo(before);
        // (4.0 x 3 + 1.0 x 1) / 4
        assertThat(after.get("cumulativeGpa").asDouble()).isEqualTo(3.25);
        assertThat(after.toString()).contains(name, code);

        // A new enrollment takes the subject as it is now.
        long later = newTerm();
        enroll(student.id(), maths, later);
        JsonNode newest = admin.get(path).ok().body().get("terms").valueStream()
                .filter(entry -> entry.get("termId").asLong() == later).findFirst().orElseThrow();
        assertThat(newest.get("subjects").get(0).get("credits").asInt()).isEqualTo(10);
    }

    @Test
    void anEnrollmentWithResultsCannotBeMoved() {
        long term = newTerm();
        Person teacher = newTeacher();
        long classRoom = newClassRoom(5, 10, teacher.id());
        Person student = newStudent(classRoom);
        Person other = newStudent(classRoom);
        long subject = newSubject(teacher);
        long enrollment = enroll(student.id(), subject, term);
        admin.post("/api/grades", grade(enrollment, 80)).ok();
        String path = "/api/enrollments/" + enrollment;

        admin.put(path, enrollment(other.id(), subject, term, "ACTIVE")).expect(409);
        admin.put(path, enrollment(student.id(), newSubject(teacher), term, "ACTIVE")).expect(409);
        admin.put(path, enrollment(student.id(), subject, newTerm(), "ACTIVE")).expect(409);
        // Its status can still change.
        admin.put(path, enrollment(student.id(), subject, term, "COMPLETED")).expect(200);

        long attended = enroll(other.id(), subject, term);
        admin.post("/api/attendances", Map.of("enrollmentId", attended,
                "attendanceDate", LocalDate.now().minusDays(1).toString(), "status", "PRESENT"));
        admin.put("/api/enrollments/" + attended, enrollment(other.id(), subject, newTerm(), "ACTIVE"))
                .expect(409);
    }

    @Test
    void lockedGradesFreezeTheRulesTheyAreReadWith() {
        long term = newTerm();
        Person teacher = newTeacher();
        Person student = newStudent(newClassRoom(5, 10, teacher.id()));
        long locked = newSubject(teacher);
        long open = newSubject(teacher);
        long gradeId = admin.post("/api/grades", grade(enroll(student.id(), locked, term), 70)).id();
        admin.post("/api/grades", grade(enroll(student.id(), open, term), 70)).ok();
        String weights = "/api/terms/" + term + "/assessment-weights";
        List<Map<String, Object>> all = List.of(Map.of("examType", "MIDTERM", "weight", 100));
        admin.post("/api/grades/lock", Map.of("gradeIds", List.of(gradeId))).expect(200);
        try {
            admin.put(weights, Map.of("weights", all)).expect(409);
            admin.put(weights, Map.of("subjectId", locked, "weights", all)).expect(409);
            admin.put(weights, Map.of("subjectId", open, "weights", all)).expect(200);
            admin.put("/api/grading-scales/default", Map.of("name", "Changed", "bands",
                    List.of(Map.of("letter", "P", "minScore", 0, "gradePoint", 4)))).expect(409);
        } finally {
            admin.post("/api/grades/unlock", Map.of("gradeIds", List.of(gradeId), "reason", "Test over"))
                    .expect(200);
        }
        admin.put(weights, Map.of("weights", all)).expect(200);
    }

    private static Map<String, Object> grade(long enrollment, int score) {
        return Map.of("enrollmentId", enrollment, "examType", "MIDTERM", "score", score,
                "examDate", LocalDate.now().minusDays(2).toString());
    }

    private static Map<String, Object> enrollment(long student, long subject, long term, String status) {
        return Map.of("studentId", student, "subjectId", subject, "termId", term,
                "enrolledDate", LocalDate.now().minusDays(30).toString(), "status", status);
    }
}
