package school_management_system.com.school_management_system;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import school_management_system.com.school_management_system.support.ApiTestBase;
import tools.jackson.databind.JsonNode;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Weekly lessons, lesson changes, exams, holidays and leave agree with each other.
 * Dates far ahead keep these bookings apart from other tests.
 */
class ScheduleIntegrityApiTest extends ApiTestBase {

    @Test
    void anExamReplacesItsClassLessonAndBlocksOthers() {
        Person teacher = newTeacher();
        Person invigilator = newTeacher();
        long subject = newSubject(teacher, invigilator);
        long sitting = newClassRoom(6, 10, null);
        long elsewhere = newClassRoom(6, 10, null);
        LocalDate day = LocalDate.now().plusDays(101);
        long ownSlot = newSlot(day.getDayOfWeek(), "09:00", "10:00", sitting, subject, teacher, unique("R"));
        String hall = unique("Hall");
        long room = newRoom(hall);
        Map<String, Object> exam = exam(newPeriod(day), subject, sitting, room, day, invigilator.id());

        // The invigilator teaches elsewhere at that time, then the hall is taken.
        long busy = newSlot(day.getDayOfWeek(), "09:30", "10:30", elsewhere, subject, invigilator, unique("R"));
        admin.post("/api/exam-sessions", exam).expect(409);
        admin.delete("/api/timetables/" + busy).ok();
        long inHall = newSlot(day.getDayOfWeek(), "09:30", "10:30", elsewhere, subject, invigilator, hall);
        Map<String, Object> noInvigilator = new HashMap<>(exam);
        noInvigilator.remove("invigilatorId");
        admin.post("/api/exam-sessions", noInvigilator).expect(409);
        admin.delete("/api/timetables/" + inHall).ok();
        long examId = admin.post("/api/exam-sessions", exam).id();

        JsonNode lessons = admin.get("/api/schedule?from=" + day + "&to=" + day + "&classRoomId=" + sitting)
                .ok().body();
        assertThat(lessons.get(0).get("status").asString()).isEqualTo("REPLACED_BY_EXAM");
        // Neither the timetable nor a lesson change may now use the invigilator or the hall.
        admin.post("/api/timetables", slot(day.getDayOfWeek(), "09:00", "10:00", elsewhere, subject, invigilator,
                unique("R"))).expect(409);
        admin.post("/api/timetables", slot(day.getDayOfWeek(), "09:00", "10:00", elsewhere, subject, teacher, hall))
                .expect(409);
        long otherSlot = newSlot(day.getDayOfWeek(), "13:00", "14:00", elsewhere, subject, teacher, unique("R"));
        admin.post("/api/schedule/changes", Map.of("timetableId", otherSlot, "lessonDate", day.toString(),
                "type", "RESCHEDULED", "reason", "Move", "newDate", day.toString(),
                "startTime", "09:00", "endTime", "10:00", "room", hall)).expect(409);
        admin.post("/api/schedule/changes", Map.of("timetableId", ownSlot, "lessonDate", day.toString(),
                "type", "SUBSTITUTED", "reason", "Cover", "substituteTeacherId", invigilator.id())).expect(409);
        // Nor may the day become a holiday, nor the invigilator go on leave.
        admin.post("/api/holidays", holiday(day)).expect(409);
        long leave = requestLeave(invigilator, day);
        admin.patch("/api/leave-requests/" + leave + "/approve", Map.of()).expect(409);
        admin.delete("/api/exam-sessions/" + examId).ok();
        admin.patch("/api/leave-requests/" + leave + "/approve", Map.of()).expect(200);
        admin.post("/api/exam-sessions", exam).expect(409);
    }

    @Test
    void theWeeklyTimetableRespectsUpcomingLessonChanges() {
        Person usual = newTeacher();
        Person cover = newTeacher();
        long subject = newSubject(usual, cover);
        long classA = newClassRoom(6, 10, null);
        long classB = newClassRoom(6, 10, null);
        LocalDate day = LocalDate.now().plusDays(150);
        long slot = newSlot(day.getDayOfWeek(), "08:00", "09:00", classA, subject, usual, unique("R"));
        long change = admin.post("/api/schedule/changes", Map.of("timetableId", slot, "lessonDate", day.toString(),
                "type", "SUBSTITUTED", "reason", "Course", "substituteTeacherId", cover.id())).ok().body()
                .get("changeId").asLong();

        // The substitute is taken on that weekday, and the changed lesson pins its slot.
        admin.post("/api/timetables", slot(day.getDayOfWeek(), "08:30", "09:30", classB, subject, cover,
                unique("R"))).expect(409);
        admin.put("/api/timetables/" + slot, slot(day.getDayOfWeek(), "11:00", "12:00", classA, subject, usual,
                unique("R"))).expect(409);
        admin.delete("/api/timetables/" + slot).expect(409);
        // A new room or title moves nothing.
        admin.put("/api/timetables/" + slot, slot(day.getDayOfWeek(), "08:00", "09:00", classA, subject, usual,
                unique("R"))).expect(200);
        admin.post("/api/holidays", holiday(day)).expect(409);
        long leave = requestLeave(cover, day);
        admin.patch("/api/leave-requests/" + leave + "/approve", Map.of()).expect(409);

        admin.delete("/api/schedule/changes/" + change).ok();
        admin.patch("/api/leave-requests/" + leave + "/approve", Map.of()).expect(200);
        admin.post("/api/schedule/changes", Map.of("timetableId", slot, "lessonDate", day.toString(),
                "type", "SUBSTITUTED", "reason", "Course", "substituteTeacherId", cover.id())).expect(409);
        admin.delete("/api/timetables/" + slot).ok();
    }

    @Test
    void aSlotAndALessonChangeCannotTakeOneTeacherAtOnce() {
        for (int round = 0; round < 3; round++) {
            Person usual = newTeacher();
            Person cover = newTeacher();
            long subject = newSubject(usual, cover);
            long classA = newClassRoom(6, 10, null);
            long classB = newClassRoom(6, 10, null);
            LocalDate day = LocalDate.now().plusDays(230 + round);
            long slot = newSlot(day.getDayOfWeek(), "08:00", "09:00", classA, subject, usual, unique("R"));

            var responses = inParallel(2, i -> i == 0
                    ? admin.post("/api/timetables", slot(day.getDayOfWeek(), "08:00", "09:00", classB, subject,
                            cover, unique("R")))
                    : admin.post("/api/schedule/changes", Map.of("timetableId", slot, "lessonDate", day.toString(),
                            "type", "SUBSTITUTED", "reason", "Course", "substituteTeacherId", cover.id())));

            assertThat(count(responses, 409)).isEqualTo(1);
        }
    }

    private long requestLeave(Person teacher, LocalDate day) {
        return teacher.api().post("/api/leave-requests", Map.of(
                "startDate", day.toString(), "endDate", day.toString(), "reason", "Away")).id();
    }

    private long newPeriod(LocalDate day) {
        long term = admin.post("/api/terms", Map.of("name", unique("Term"),
                "startDate", day.minusDays(5).toString(), "endDate", day.plusDays(5).toString())).id();
        return admin.post("/api/exam-periods", Map.of("termId", term, "examType", "FINAL",
                "name", unique("Exams"), "startDate", day.toString(), "endDate", day.toString())).id();
    }

    private long newRoom(String name) {
        return admin.post("/api/rooms", Map.of("name", name, "capacity", 30)).id();
    }

    private long newSlot(DayOfWeek day, String start, String end, long classRoom, long subject, Person teacher,
            String room) {
        return admin.post("/api/timetables", slot(day, start, end, classRoom, subject, teacher, room)).id();
    }

    private Map<String, Object> slot(DayOfWeek day, String start, String end, long classRoom, long subject,
            Person teacher, String room) {
        return Map.of("title", unique("Lesson"), "dayOfWeek", day.name(), "startTime", start, "endTime", end,
                "room", room, "classRoomId", classRoom, "subjectId", subject, "teacherId", teacher.id());
    }

    private static Map<String, Object> exam(long period, long subject, long classRoom, long room, LocalDate day,
            long invigilator) {
        return Map.of("examPeriodId", period, "subjectId", subject, "classRoomId", classRoom, "roomId", room,
                "invigilatorId", invigilator, "examDate", day.toString(), "startTime", "09:00", "endTime", "11:00");
    }

    private Map<String, Object> holiday(LocalDate day) {
        return Map.of("name", unique("Holiday"), "startDate", day.toString(), "endDate", day.toString());
    }
}
