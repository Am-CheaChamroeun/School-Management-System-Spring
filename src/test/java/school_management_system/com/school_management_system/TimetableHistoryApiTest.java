package school_management_system.com.school_management_system;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import school_management_system.com.school_management_system.support.ApiClient;
import school_management_system.com.school_management_system.support.ApiTestBase;
import tools.jackson.databind.JsonNode;

/** Weekly slots with start and end dates, and the class list of a lesson. */
class TimetableHistoryApiTest extends ApiTestBase {

    private final LocalDate today = LocalDate.now();

    private Person leaving;
    private Person arriving;
    private Person student;
    private long classRoom;
    private long subject;
    private long enrollment;

    @BeforeEach
    void school() {
        leaving = newTeacher();
        arriving = newTeacher();
        subject = newSubject(leaving, arriving);
        classRoom = newClassRoom(7, 30, null);
        student = newStudent(classRoom);
        enrollment = enroll(student.id(), subject, newTerm());
    }

    private Map<String, Object> slot(Person teacher, LocalDate from, LocalDate to) {
        Map<String, Object> request = new HashMap<>(Map.of("title", "Lesson",
                "dayOfWeek", today.getDayOfWeek().name(), "startTime", "00:00", "endTime", "00:30",
                "classRoomId", classRoom, "subjectId", subject, "teacherId", teacher.id()));
        request.put("validFrom", from == null ? null : from.toString());
        request.put("validTo", to == null ? null : to.toString());
        return request;
    }

    private static List<Long> ids(ApiClient.Response response) {
        List<Long> ids = new ArrayList<>();
        response.expect(200).body().forEach(item -> ids.add(item.get("id").asLong()));
        return ids;
    }

    @Test
    void aReplacedSlotIsKeptAndTheNewTeacherTakesOver() {
        long old = admin.post("/api/timetables", slot(leaving, today.minusDays(40), null)).id();
        // The two would run side by side, so the successor is refused until the old one ends.
        admin.post("/api/timetables", slot(arriving, today, null)).expect(409);

        admin.patch("/api/timetables/" + old + "/end", Map.of("lastDate", today.minusDays(1).toString()))
                .expect(200);
        long next = admin.post("/api/timetables", slot(arriving, today, null)).id();

        String list = "/api/timetables/classroom/" + classRoom;
        assertThat(ids(admin.get(list))).containsExactly(next);
        assertThat(ids(admin.get(list + "?includeEnded=true"))).containsExactlyInAnyOrder(old, next);
        // History cannot be rewritten.
        admin.put("/api/timetables/" + old, slot(leaving, today.minusDays(40), null)).expect(409);
        admin.delete("/api/timetables/" + old).expect(409);
        admin.patch("/api/timetables/" + old + "/end", Map.of("lastDate", today.toString())).expect(409);
        // Access follows the slot in force today.
        Map<String, Object> grade = Map.of("enrollmentId", enrollment, "examType", "QUIZ", "score", 70,
                "examDate", today.toString());
        leaving.api().post("/api/grades", grade).expect(403);
        leaving.api().get("/api/students/" + student.id()).expect(403);
        arriving.api().post("/api/grades", grade).ok();

        JsonNode lessons = admin.get("/api/schedule?from=" + today.minusDays(7) + "&to=" + today
                + "&classRoomId=" + classRoom).ok().body();
        assertThat(lessons.size()).isEqualTo(2);
        assertThat(lessons.get(0).get("teacher").get("id").asLong()).isEqualTo(leaving.id());
        assertThat(lessons.get(1).get("teacher").get("id").asLong()).isEqualTo(arriving.id());
    }

    @Test
    void periodsThatDoNotMeetMayShareATimeAndDatesAreChecked() {
        admin.post("/api/timetables", slot(leaving, today.plusDays(1), today.plusDays(30))).ok();
        admin.post("/api/timetables", slot(leaving, today.plusDays(31), today.plusDays(60))).ok();
        admin.post("/api/timetables", slot(arriving, today.plusDays(30), null)).expect(409);
        admin.post("/api/timetables", slot(arriving, today.plusDays(90), today.plusDays(80))).expect(400);
        // A slot that has not started gives no access yet.
        leaving.api().get("/api/students/" + student.id()).expect(403);
    }

    @Test
    void overlappingSlotsRequestedTogetherLeaveOnlyOne() {
        var responses = inParallel(4, i -> admin.post("/api/timetables", slot(leaving, today, null)));

        assertThat(count(responses, 409)).isEqualTo(3);
    }

    @Test
    void aSlotCannotEndBeforeALessonThatWasMovedOrRewriteThePast() {
        long id = admin.post("/api/timetables", slot(leaving, null, null)).id();
        admin.post("/api/schedule/changes", Map.of("timetableId", id,
                "lessonDate", today.plusDays(7).toString(), "type", "CANCELLED", "reason", "Trip")).ok();

        admin.patch("/api/timetables/" + id + "/end", Map.of("lastDate", today.toString())).expect(409);
        // Replacing the slot is held to the same limits.
        admin.put("/api/timetables/" + id, slot(leaving, null, today)).expect(409);
        admin.put("/api/timetables/" + id, slot(leaving, null, today.minusDays(7))).expect(400);
        admin.patch("/api/timetables/" + id + "/end", Map.of("lastDate", today.minusDays(7).toString()))
                .expect(400);
        leaving.api().patch("/api/timetables/" + id + "/end",
                Map.of("lastDate", today.plusDays(14).toString())).expect(403);
        admin.patch("/api/timetables/" + id + "/end", Map.of("lastDate", today.plusDays(14).toString()))
                .expect(200);
        admin.post("/api/schedule/changes", Map.of("timetableId", id,
                "lessonDate", today.plusDays(21).toString(), "type", "CANCELLED", "reason", "Late"))
                .expect(400);
    }

    @Test
    void theRosterShowsWhoIsExpectedAndWhatWasRecorded() {
        long id = admin.post("/api/timetables", slot(leaving, null, null)).id();
        String roster = "/api/schedule/slots/" + id + "/roster";

        JsonNode before = leaving.api().get(roster).ok().body();
        assertThat(before.size()).isEqualTo(1);
        assertThat(before.get(0).get("enrollmentId").asLong()).isEqualTo(enrollment);
        assertThat(before.get(0).get("attendanceStatus").isNull()).isTrue();
        assertThat(leaving.api().get("/api/dashboard").ok().body().get("waiting")
                .get("lessonsWithoutAttendance").asLong()).isEqualTo(1);

        leaving.api().post("/api/attendances", Map.of("enrollmentId", enrollment,
                "attendanceDate", today.toString(), "status", "LATE")).ok();

        assertThat(leaving.api().get(roster + "?date=" + today).ok().body()
                .get(0).get("attendanceStatus").asString()).isEqualTo("LATE");
        assertThat(leaving.api().get("/api/dashboard").ok().body().get("waiting")
                .get("lessonsWithoutAttendance").asLong()).isZero();
        leaving.api().get(roster + "?date=" + today.plusDays(1)).expect(400);
        arriving.api().get(roster).expect(403);
        student.api().get(roster).expect(403);
        newGuardian(student.id()).api().get(roster).expect(403);
    }
}
