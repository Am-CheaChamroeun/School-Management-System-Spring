package school_management_system.com.school_management_system;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;

import school_management_system.com.school_management_system.support.ApiTestBase;

import static org.assertj.core.api.Assertions.assertThat;

/** Exam rooms and sessions. */
class ExamSessionApiTest extends ApiTestBase {

    @Test
    void sessionsFitThePeriodTheRoomAndTheCalendar() {
        long classA = newClassRoom(6, 10, null);
        long classB = newClassRoom(6, 10, null);
        Person student = newStudent(classA);
        newStudent(classA);
        Person other = newStudent(classB);
        LocalDate day = LocalDate.now().plusDays(10);
        long period = newPeriod(day, day.plusDays(4));
        long subject = newSubject();
        long small = newRoom(1);
        long hall = newRoom(30);
        long second = newRoom(30);
        Person invigilator = newTeacher();

        admin.post("/api/exam-sessions", session(period, subject, classA, small, day)).expect(409);
        admin.post("/api/exam-sessions", session(period, subject, classA, hall, day.minusDays(1))).expect(400);
        invigilator.api().post("/api/exam-sessions", session(period, subject, classA, hall, day)).expect(403);
        Map<String, Object> first = new HashMap<>(session(period, subject, classA, hall, day));
        first.put("invigilatorId", invigilator.id());
        long id = admin.post("/api/exam-sessions", first).id();
        // Same room, then same invigilator, then same class and subject.
        admin.post("/api/exam-sessions", session(period, subject, classB, hall, day)).expect(409);
        Map<String, Object> sameInvigilator = new HashMap<>(session(period, subject, classB, second, day));
        sameInvigilator.put("invigilatorId", invigilator.id());
        admin.post("/api/exam-sessions", sameInvigilator).expect(409);
        admin.post("/api/exam-sessions", session(period, subject, classA, second, day.plusDays(1))).expect(409);
        admin.post("/api/exam-sessions", session(period, subject, classB, second, day)).id();

        String list = "/api/exam-sessions?examPeriodId=" + period;
        assertThat(admin.get(list).ok().body().size()).isEqualTo(2);
        assertThat(student.api().get(list).ok().body().size()).isEqualTo(1);
        assertThat(student.api().get(list).ok().body().get(0).get("id").asLong()).isEqualTo(id);
        assertThat(newGuardian(other.id()).api().get(list).ok().body().get(0).get("classRoom").get("id").asLong())
                .isEqualTo(classB);

        admin.put("/api/rooms/" + hall, Map.of("name", unique("Hall"), "capacity", 1)).expect(409);
        admin.delete("/api/rooms/" + hall).expect(409);
        admin.put("/api/exam-periods/" + period, periodRequest(day.plusDays(1), day.plusDays(4))).expect(409);
        admin.delete("/api/exam-periods/" + period).expect(409);
        admin.delete("/api/exam-sessions/" + id).ok();
        admin.delete("/api/rooms/" + hall).ok();
    }

    @Test
    void aRoomIsBookedOnceWhenRequestsArriveTogether() {
        LocalDate day = LocalDate.now().plusDays(20);
        long period = newPeriod(day, day);
        long room = newRoom(30);
        long[] classRooms = new long[5];
        for (int i = 0; i < classRooms.length; i++) {
            classRooms[i] = newClassRoom(6, 10, null);
        }
        long subject = newSubject();

        var responses = inParallel(classRooms.length,
                i -> admin.post("/api/exam-sessions", session(period, subject, classRooms[i], room, day)));

        assertThat(count(responses, 200)).isEqualTo(1);
        assertThat(count(responses, 409)).isEqualTo(4);
    }

    @Test
    void roomNamesAreUniqueIgnoringCase() {
        String name = unique("Lab");
        admin.post("/api/rooms", Map.of("name", name, "capacity", 20)).ok();

        admin.post("/api/rooms", Map.of("name", " " + name.toUpperCase() + " ", "capacity", 20)).expect(409);
    }

    private long newRoom(int capacity) {
        return admin.post("/api/rooms", Map.of("name", unique("Room"), "capacity", capacity)).id();
    }

    private Map<String, Object> periodRequest(LocalDate start, LocalDate end) {
        return Map.of("termId", newTerm(), "examType", "FINAL", "name", unique("Exams"),
                "startDate", start.toString(), "endDate", end.toString());
    }

    private long newPeriod(LocalDate start, LocalDate end) {
        return admin.post("/api/exam-periods", periodRequest(start, end)).id();
    }

    private static Map<String, Object> session(long period, long subject, long classRoom, long room, LocalDate date) {
        return Map.of("examPeriodId", period, "subjectId", subject, "classRoomId", classRoom, "roomId", room,
                "examDate", date.toString(), "startTime", "09:00", "endTime", "11:00");
    }
}
