package school_management_system.com.school_management_system;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import school_management_system.com.school_management_system.support.ApiClient;
import school_management_system.com.school_management_system.support.ApiTestBase;
import tools.jackson.databind.JsonNode;

/** Regression tests for audit findings H8 to H11 and M3: simultaneous requests cannot break a rule. */
class ConcurrentBookingApiTest extends ApiTestBase {

    private Map<String, Object> slot(String room, long classRoom, long subject, long teacher,
            DayOfWeek day, String start, String end) {
        return Map.of("title", "Lesson", "dayOfWeek", day.name(), "startTime", start, "endTime", end,
                "room", room, "classRoomId", classRoom, "subjectId", subject, "teacherId", teacher);
    }

    @Test
    void h8_oneRoomCannotHoldTwoClassesAtOnce() {
        Person first = newTeacher();
        Person second = newTeacher();
        long subject = newSubject(first, second);
        String room = unique("Lab");

        admin.post("/api/timetables", slot(room, newClassRoom(7, 30, null), subject, first.id(),
                DayOfWeek.MONDAY, "08:00", "09:00")).ok();
        long otherClass = newClassRoom(7, 30, null);

        admin.post("/api/timetables", slot(room, otherClass, subject, second.id(),
                DayOfWeek.MONDAY, "08:30", "09:30")).expect(409);
        // Different spacing and capitals still name the same room.
        admin.post("/api/timetables", slot("  " + room.toUpperCase() + " ", otherClass, subject, second.id(),
                DayOfWeek.MONDAY, "08:30", "09:30")).expect(409);
        // Back-to-back lessons are fine.
        admin.post("/api/timetables", slot(room, otherClass, subject, second.id(),
                DayOfWeek.MONDAY, "09:00", "10:00")).ok();
    }

    @Test
    void h8_h9_parallelBookingsCreateOnlyOneSlot() {
        Person teacher = newTeacher();
        long subject = newSubject(teacher);
        long classRoom = newClassRoom(7, 30, null);
        String room = unique("Hall");

        List<ApiClient.Response> responses = inParallel(8, i -> admin.post("/api/timetables",
                slot(room, classRoom, subject, teacher.id(), DayOfWeek.WEDNESDAY, "08:00", "09:00")));

        assertThat(responses).filteredOn(r -> r.status() / 100 == 2).hasSize(1);
        assertThat(count(responses, 409)).isEqualTo(7);
    }

    @Test
    void h9_parallelBookingsOfOneTeacherInDifferentRoomsCreateOnlyOneSlot() {
        Person teacher = newTeacher();
        long subject = newSubject(teacher);
        List<Long> classRooms = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            classRooms.add(newClassRoom(7, 30, null));
        }

        List<ApiClient.Response> responses = inParallel(6, i -> admin.post("/api/timetables",
                slot(unique("R"), classRooms.get(i), subject, teacher.id(), DayOfWeek.THURSDAY, "08:00", "09:00")));

        assertThat(responses).filteredOn(r -> r.status() / 100 == 2).hasSize(1);
        assertThat(count(responses, 409)).isEqualTo(5);
    }

    @Test
    void h10_parallelCheckInsOpenOneSession() {
        ApiClient student = newStudent(null).api();

        List<ApiClient.Response> responses = inParallel(8, i -> student.post("/api/check-ins/check-in", null));

        assertThat(responses).filteredOn(r -> r.status() / 100 == 2).hasSize(1);
        assertThat(responses).filteredOn(r -> r.status() >= 500).isEmpty();
        assertThat(student.get("/api/check-ins/me").expect(200).body().get("data").size()).isEqualTo(1);
        student.post("/api/check-ins/check-out", null).ok();
        student.post("/api/check-ins/check-in", null).ok();
    }

    @Test
    void h11_parallelActivationsLeaveExactlyOneCurrentTerm() {
        List<Long> terms = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            terms.add(newTerm());
        }

        List<ApiClient.Response> responses = inParallel(8,
                i -> admin.patch("/api/terms/" + terms.get(i % 4) + "/activate", null));

        assertThat(responses).filteredOn(r -> r.status() >= 500).isEmpty();
        admin.get("/api/terms/current").expect(200);
        int current = 0;
        for (JsonNode term : admin.get("/api/terms").expect(200).body()) {
            current += term.get("current").asBoolean() ? 1 : 0;
        }
        assertThat(current).isEqualTo(1);
    }

    @Test
    void m3_parallelPostingOfOneGradeSavesItOnce() {
        Person student = newStudent(null);
        long enrollment = enroll(student.id(), newSubject(newTeacher()), newTerm());
        Map<String, Object> grade = Map.of("enrollmentId", enrollment, "examType", "FINAL", "score", 88,
                "examDate", LocalDate.now().toString());

        List<ApiClient.Response> responses = inParallel(8, i -> admin.post("/api/grades", grade));

        assertThat(responses).filteredOn(r -> r.status() / 100 == 2).hasSize(1);
        assertThat(count(responses, 409)).isEqualTo(7);
    }
}
