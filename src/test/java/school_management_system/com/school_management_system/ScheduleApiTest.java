package school_management_system.com.school_management_system;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;

import school_management_system.com.school_management_system.support.ApiTestBase;
import tools.jackson.databind.JsonNode;

import static org.assertj.core.api.Assertions.assertThat;

/** Cancelled, moved and substituted lessons. Every test uses its own teachers and classrooms. */
class ScheduleApiTest extends ApiTestBase {

    @Test
    void aSubstituteTakesOverOneLessonAndOnlyThatOne() {
        Person usual = newTeacher();
        Person cover = newTeacher();
        long subject = newSubject(usual, cover);
        long classRoom = newClassRoom(5, 10, null);
        Person student = newStudent(classRoom);
        long enrollment = enroll(student.id(), subject, newTerm());
        LocalDate today = LocalDate.now();
        long slot = newSlot(today.getDayOfWeek(), "08:00", "09:00", classRoom, subject, usual);
        Map<String, Object> present = Map.of(
                "enrollmentId", enrollment, "attendanceDate", today.toString(), "status", "PRESENT");
        cover.api().post("/api/attendances", present).expect(403);

        JsonNode change = admin.post("/api/schedule/changes",
                substitution(slot, today, cover.id())).ok().body();

        long changeId = change.get("changeId").asLong();
        assertThat(change.get("status").asString()).isEqualTo("SUBSTITUTED");
        assertThat(change.get("originalTeacher").get("id").asLong()).isEqualTo(usual.id());
        admin.post("/api/schedule/changes", substitution(slot, today, cover.id())).expect(409);
        String path = "/api/schedule?from=" + today + "&to=" + today;
        for (Person person : new Person[] {usual, cover, student}) {
            JsonNode lessons = person.api().get(path).ok().body();
            assertThat(lessons.size()).as(lessons.toString()).isEqualTo(1);
            assertThat(lessons.get(0).get("teacher").get("id").asLong()).isEqualTo(cover.id());
        }
        assertThat(newStudent(null).api().get(path).ok().body().size()).isZero();
        assertThat(cover.api().get("/api/schedule/changes/" + changeId + "/roster").ok().body()
                .get(0).get("enrollmentId").asLong()).isEqualTo(enrollment);
        usual.api().get("/api/schedule/changes/" + changeId + "/roster").expect(403);
        student.api().get("/api/schedule/changes/" + changeId + "/roster").expect(403);
        assertThat(student.api().get("/api/notifications").ok().text()).contains("will be taught by");
        // Only on the day covered.
        cover.api().post("/api/attendances", Map.of("enrollmentId", enrollment,
                "attendanceDate", today.minusWeeks(1).toString(), "status", "PRESENT")).expect(403);
        long attendance = cover.api().post("/api/attendances", present).id();
        // And not by moving the record to another day afterwards.
        cover.api().put("/api/attendances/" + attendance, Map.of("enrollmentId", enrollment,
                "attendanceDate", today.minusWeeks(1).toString(), "status", "ABSENT")).expect(403);
    }

    @Test
    void changesCannotCreateClashes() {
        Person first = newTeacher();
        Person second = newTeacher();
        Person unqualified = newTeacher();
        long subject = newSubject(first, second);
        long classA = newClassRoom(5, 10, null);
        long classB = newClassRoom(5, 10, null);
        LocalDate day = LocalDate.now().plusDays(7);
        long slotA = newSlot(day.getDayOfWeek(), "10:00", "11:00", classA, subject, first);
        long slotB = newSlot(day.getDayOfWeek(), "10:00", "11:00", classB, subject, second);
        long laterB = newSlot(day.getDayOfWeek(), "13:00", "14:00", classB, subject, first);

        admin.post("/api/schedule/changes", substitution(slotA, day, second.id())).expect(409);
        admin.post("/api/schedule/changes", substitution(slotA, day, unqualified.id())).expect(400);
        admin.post("/api/schedule/changes", substitution(slotA, day, first.id())).expect(400);
        admin.post("/api/schedule/changes", substitution(slotA, day.plusDays(1), second.id())).expect(400);
        // The teacher, then the class, is busy at the new time.
        admin.post("/api/schedule/changes", move(slotA, day, day, "13:30", "14:30")).expect(409);
        admin.post("/api/schedule/changes", move(laterB, day, day, "10:30", "11:30")).expect(409);
        admin.post("/api/schedule/changes", move(slotA, day, day, "10:00", "11:00")).expect(400);
        first.api().post("/api/schedule/changes", cancellation(slotB, day)).expect(403);

        // Cancelling frees the second teacher to cover the first class.
        long cancelled = admin.post("/api/schedule/changes", cancellation(slotB, day)).ok().body()
                .get("changeId").asLong();
        long covered = admin.post("/api/schedule/changes", substitution(slotA, day, second.id())).ok().body()
                .get("changeId").asLong();
        // The cancelled lesson cannot come back while its teacher is covering another.
        admin.delete("/api/schedule/changes/" + cancelled).expect(409);
        admin.delete("/api/schedule/changes/" + covered).ok();
        admin.delete("/api/schedule/changes/" + cancelled).ok();

        LocalDate past = day.minusWeeks(2);
        long old = admin.post("/api/schedule/changes", cancellation(slotA, past)).ok().body()
                .get("changeId").asLong();
        admin.delete("/api/schedule/changes/" + old).expect(409);
        // History stays when the weekly slot itself is removed.
        admin.delete("/api/timetables/" + slotA).ok();
        assertThat(admin.get("/api/schedule?from=" + past + "&to=" + past + "&classRoomId=" + classA).ok().body()
                .get(0).get("status").asString()).isEqualTo("CANCELLED");
        admin.get("/api/schedule?from=" + day + "&to=" + day.plusDays(40)).expect(400);
    }

    @Test
    void twoLessonsCannotBeMovedIntoOneRoomAtOnce() {
        Person first = newTeacher();
        Person second = newTeacher();
        long subject = newSubject(first, second);
        LocalDate day = LocalDate.now().plusDays(14);
        long slotA = newSlot(day.getDayOfWeek(), "15:00", "16:00", newClassRoom(5, 10, null), subject, first);
        long slotB = newSlot(day.getDayOfWeek(), "15:00", "16:00", newClassRoom(5, 10, null), subject, second);
        String room = unique("Hall");

        var responses = inParallel(2, i -> {
            Map<String, Object> request = new HashMap<>(
                    move(i == 0 ? slotA : slotB, day, day, "17:00", "18:00"));
            request.put("room", room);
            return admin.post("/api/schedule/changes", request);
        });

        assertThat(count(responses, 200)).isEqualTo(1);
        assertThat(count(responses, 409)).isEqualTo(1);
    }

    private long newSlot(DayOfWeek day, String start, String end, long classRoom, long subject, Person teacher) {
        return admin.post("/api/timetables", Map.of(
                "title", unique("Lesson"), "dayOfWeek", day.name(), "startTime", start, "endTime", end,
                "room", unique("R"), "classRoomId", classRoom, "subjectId", subject,
                "teacherId", teacher.id())).id();
    }

    private static Map<String, Object> cancellation(long slot, LocalDate date) {
        return Map.of("timetableId", slot, "lessonDate", date.toString(), "type", "CANCELLED", "reason", "Trip");
    }

    private static Map<String, Object> substitution(long slot, LocalDate date, long teacher) {
        return Map.of("timetableId", slot, "lessonDate", date.toString(), "type", "SUBSTITUTED",
                "reason", "Training day", "substituteTeacherId", teacher);
    }

    private static Map<String, Object> move(long slot, LocalDate date, LocalDate newDate, String start, String end) {
        return Map.of("timetableId", slot, "lessonDate", date.toString(), "type", "RESCHEDULED",
                "reason", "Assembly", "newDate", newDate.toString(), "startTime", start, "endTime", end);
    }
}
