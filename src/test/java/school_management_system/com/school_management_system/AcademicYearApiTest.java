package school_management_system.com.school_management_system;

import java.time.LocalDate;
import java.util.Map;

import org.junit.jupiter.api.Test;

import school_management_system.com.school_management_system.support.ApiTestBase;
import tools.jackson.databind.JsonNode;

import static org.assertj.core.api.Assertions.assertThat;

/** Year activation and closure. Uses years long past so no other test's dates overlap them. */
class AcademicYearApiTest extends ApiTestBase {

    @Test
    void closingAYearMakesItsRecordsReadOnly() {
        long year = newYear(1991);
        long nextYear = newYear(1992);
        long term = newPastTerm(1991);
        long loose = newPastTerm(1993);
        admin.put("/api/academic-years/" + year + "/terms/" + loose, null).expect(400);
        admin.put("/api/academic-years/" + year + "/terms/" + term, null).expect(200);
        Person teacher = newTeacher();
        long subject = newSubject(teacher);
        Person student = newStudent(newClassRoom(5, 10, teacher.id()));
        long enrollment = admin.post("/api/enrollments", Map.of("studentId", student.id(), "subjectId", subject,
                "termId", term, "enrolledDate", "1991-02-01", "status", "ACTIVE")).id();
        Map<String, Object> grade = Map.of(
                "enrollmentId", enrollment, "examType", "QUIZ", "score", 65, "examDate", "1991-03-05");
        long gradeId = admin.post("/api/grades", grade).id();
        long attendanceId = admin.post("/api/attendances", Map.of(
                "enrollmentId", enrollment, "attendanceDate", "1991-03-05", "status", "PRESENT")).id();

        admin.patch("/api/academic-years/" + year + "/close", null).expect(409);
        admin.patch("/api/academic-years/" + year + "/activate", null).expect(200);
        admin.patch("/api/academic-years/" + nextYear + "/activate", null).expect(409);
        JsonNode check = admin.get("/api/academic-years/" + year + "/closure-check").ok().body();
        assertThat(check.get("canClose").asBoolean()).as(check.toString()).isTrue();
        assertThat(check.get("enrollmentsToComplete").asLong()).isEqualTo(1);
        teacher.api().patch("/api/academic-years/" + year + "/close", null).expect(403);

        admin.patch("/api/academic-years/" + year + "/close", null).expect(200);

        assertThat(admin.get("/api/enrollments/" + enrollment).ok().body().get("status").asString())
                .isEqualTo("COMPLETED");
        admin.put("/api/grades/" + gradeId, grade).expect(409);
        admin.delete("/api/grades/" + gradeId).expect(409);
        admin.post("/api/grades", Map.of(
                "enrollmentId", enrollment, "examType", "FINAL", "score", 90, "examDate", "1991-04-05")).expect(409);
        admin.post("/api/attendances", Map.of(
                "enrollmentId", enrollment, "attendanceDate", "1991-03-06", "status", "ABSENT")).expect(409);
        admin.delete("/api/attendances/" + attendanceId).expect(409);
        admin.delete("/api/enrollments/" + enrollment).expect(409);
        admin.post("/api/enrollments", Map.of("studentId", student.id(), "subjectId", newSubject(), "termId", term,
                "enrolledDate", "1991-02-01", "status", "ACTIVE")).expect(409);
        admin.put("/api/terms/" + term, Map.of(
                "name", unique("Term"), "startDate", "1991-01-10", "endDate", "1991-06-10")).expect(409);
        admin.delete("/api/terms/" + term).expect(409);
        admin.patch("/api/terms/" + term + "/open-registration", null).expect(409);
        admin.put("/api/academic-years/" + year, yearRequest(1991)).expect(409);
        admin.patch("/api/academic-years/" + year + "/activate", null).expect(409);
        // Reading still works, and the next year can now take over.
        student.api().get("/api/grades/" + gradeId).expect(200);
        admin.patch("/api/academic-years/" + nextYear + "/activate", null).expect(200);
        JsonNode blockers = admin.get("/api/academic-years/" + nextYear + "/closure-check").ok().body();
        assertThat(blockers.get("blockers").toString()).contains("no terms");
        admin.delete("/api/academic-years/" + nextYear).expect(409);
        // Only one year may be active, and other tests need their turn.
        admin.put("/api/academic-years/" + nextYear + "/terms/" + newPastTerm(1992), null).expect(200);
        admin.patch("/api/academic-years/" + nextYear + "/close", null).expect(200);
    }

    @Test
    void yearsCannotOverlapAndMustEndAfterTheyStart() {
        newYear(1981);

        admin.post("/api/academic-years", Map.of(
                "name", unique("Year"), "startDate", "1981-06-01", "endDate", "1982-05-30")).expect(409);
        admin.post("/api/academic-years", Map.of(
                "name", unique("Year"), "startDate", "1983-06-01", "endDate", "1983-05-30")).expect(400);
    }

    private Map<String, Object> yearRequest(int year) {
        return Map.of("name", unique("Year"),
                "startDate", LocalDate.of(year, 1, 1).toString(),
                "endDate", LocalDate.of(year, 12, 31).toString());
    }

    private long newYear(int year) {
        return admin.post("/api/academic-years", yearRequest(year)).id();
    }

    private long newPastTerm(int year) {
        return admin.post("/api/terms", Map.of("name", unique("Term"),
                "startDate", LocalDate.of(year, 1, 10).toString(),
                "endDate", LocalDate.of(year, 6, 10).toString())).id();
    }
}
