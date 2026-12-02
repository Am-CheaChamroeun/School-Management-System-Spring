package school_management_system.com.school_management_system;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import school_management_system.com.school_management_system.support.ApiClient;
import school_management_system.com.school_management_system.support.ApiTestBase;
import tools.jackson.databind.JsonNode;

/** Regression tests for audit findings M5, M12 and M15 against a real database. */
class YearEndApiTest extends ApiTestBase {

    private Map<String, Object> studentRequest(Long classRoom) {
        return Map.of("firstName", "Seat", "lastName", "Taker", "email", unique("seat") + "@test.invalid",
                "classRoomId", classRoom);
    }

    private Long classRoomOf(long student) {
        JsonNode classRoom = admin.get("/api/students/" + student).expect(200).body().get("classRoom");
        return classRoom == null || classRoom.isNull() ? null : classRoom.get("id").asLong();
    }

    @Test
    void m5_parallelEnrolmentsNeverExceedCapacity() {
        long classRoom = newClassRoom(7, 3, null);

        List<ApiClient.Response> responses = inParallel(10,
                i -> admin.post("/api/students", studentRequest(classRoom)));

        assertThat(responses).filteredOn(r -> r.status() / 100 == 2).hasSize(3);
        assertThat(count(responses, 409)).isEqualTo(7);
        admin.put("/api/classrooms/" + classRoom,
                Map.of("name", unique("Room"), "gradeLevel", 7, "capacity", 2)).expect(409);
    }

    @Test
    void m12_reportsKeepResultsWithTheClassWhereTheyWereEarned() {
        long lower = newClassRoom(7, 30, null);
        long upper = newClassRoom(8, 30, null);
        Person student = newStudent(lower);
        long subject = newSubject(newTeacher());
        long enrollment = enroll(student.id(), subject, newTerm());
        String today = LocalDate.now().toString();
        admin.post("/api/grades", Map.of("enrollmentId", enrollment, "examType", "FINAL", "score", 80,
                "examDate", today)).ok();
        admin.post("/api/attendances",
                Map.of("enrollmentId", enrollment, "attendanceDate", today, "status", "LATE")).ok();

        admin.post("/api/rollover/execute", Map.of(
                "mappings", List.of(Map.of("fromClassRoomId", lower, "toClassRoomId", upper)))).expect(200);
        assertThat(classRoomOf(student.id())).isEqualTo(upper);

        JsonNode oldClass = admin.get("/api/reports/class-performance?classroomId=" + lower).expect(200).body();
        assertThat(oldClass.get("subjectAverages").get(0).get("averageScore").asDouble()).isEqualTo(80.0);
        JsonNode newClass = admin.get("/api/reports/class-performance?classroomId=" + upper).expect(200).body();
        assertThat(newClass.get("subjectAverages").get(0).get("gradeCount").asLong()).isZero();

        JsonNode summary = admin.get("/api/reports/attendance-summary?from=" + today + "&to=" + today)
                .expect(200).body();
        for (JsonNode row : summary.get("classRooms")) {
            if (row.get("classRoomId").asLong() == lower) {
                assertThat(row.get("recordCount").asLong()).isEqualTo(1);
                assertThat(row.get("lateCount").asLong()).isEqualTo(1);
            }
            if (row.get("classRoomId").asLong() == upper) {
                assertThat(row.get("recordCount").asLong()).isZero();
            }
        }
    }

    @Test
    void m15_applyingTheSamePlanTwiceMovesNobodyTwice() {
        long grade7 = newClassRoom(7, 30, null);
        long grade8 = newClassRoom(8, 30, null);
        long grade9 = newClassRoom(9, 30, null);
        long mover = newStudent(grade7).id();
        long senior = newStudent(grade8).id();
        long repeater = newStudent(grade7).id();
        // Listed from the top down, as an administrator would.
        Map<String, Object> plan = Map.of(
                "mappings", List.of(Map.of("fromClassRoomId", grade8, "toClassRoomId", grade9),
                        Map.of("fromClassRoomId", grade7, "toClassRoomId", grade8)),
                "heldBackStudentIds", List.of(repeater));

        List<ApiClient.Response> responses = inParallel(4, i -> admin.post("/api/rollover/execute", plan));

        assertThat(responses).filteredOn(r -> r.status() == 200).hasSize(1);
        assertThat(count(responses, 409)).isEqualTo(3);
        assertThat(classRoomOf(mover)).isEqualTo(grade8);
        assertThat(classRoomOf(senior)).isEqualTo(grade9);
        assertThat(classRoomOf(repeater)).isEqualTo(grade7);

        // Even without naming the repeater, a second run leaves them held back.
        admin.post("/api/rollover/execute", Map.of("mappings",
                List.of(Map.of("fromClassRoomId", grade7, "toClassRoomId", grade8)))).expect(409);
        assertThat(classRoomOf(repeater)).isEqualTo(grade7);
    }

    @Test
    void aRolloverBelongsToTheAcademicYearBeingFinished() {
        LocalDate today = LocalDate.now();
        long planned = newAcademicYear(today.plusDays(400), today.plusDays(700));
        long finishing = newAcademicYear(today.minusDays(300), today.plusDays(10));
        long term = admin.post("/api/terms", Map.of("name", unique("Term"),
                "startDate", today.minusDays(100).toString(), "endDate", today.minusDays(5).toString())).id();
        admin.put("/api/academic-years/" + finishing + "/terms/" + term, null).expect(200);
        admin.patch("/api/academic-years/" + finishing + "/activate", null).expect(200);
        long lower = newClassRoom(7, 30, null);
        long upper = newClassRoom(8, 30, null);
        newStudent(lower);
        List<Map<String, Long>> moves = List.of(Map.of("fromClassRoomId", lower, "toClassRoomId", upper));

        admin.post("/api/rollover/preview", Map.of("mappings", moves, "academicYearId", planned)).expect(409);
        admin.post("/api/rollover/preview", Map.of("mappings", moves, "academicYearId", 999999999)).expect(404);
        assertThat(admin.post("/api/rollover/execute", Map.of("mappings", moves)).ok().body()
                .get("cycle").asString()).isEqualTo("AY-" + finishing);
        // Moving them back and repeating shows that the year, not the calendar, is remembered.
        assertThat(admin.post("/api/rollover/preview", Map.of("mappings",
                List.of(Map.of("fromClassRoomId", upper, "toClassRoomId", lower)),
                "academicYearId", finishing)).ok().body().get("alreadyProcessedCount").asInt()).isEqualTo(1);

        // Only one year may be active, and other tests need their turn.
        admin.patch("/api/academic-years/" + finishing + "/close", null).expect(200);
        admin.delete("/api/academic-years/" + planned).ok();
    }

    private long newAcademicYear(LocalDate start, LocalDate end) {
        return admin.post("/api/academic-years", Map.of(
                "name", unique("Year"), "startDate", start.toString(), "endDate", end.toString())).id();
    }
}
