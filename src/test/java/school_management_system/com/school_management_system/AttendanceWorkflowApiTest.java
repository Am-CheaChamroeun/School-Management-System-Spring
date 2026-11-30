package school_management_system.com.school_management_system;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import school_management_system.com.school_management_system.support.ApiClient;
import school_management_system.com.school_management_system.support.ApiTestBase;
import tools.jackson.databind.JsonNode;

class AttendanceWorkflowApiTest extends ApiTestBase {

    private final LocalDate today = LocalDate.now();

    private Person teacher;
    private Person student;
    private Person parent;
    private long classRoom;
    private long term;
    private long subject;
    private long enrollment;

    @BeforeEach
    void school() {
        teacher = newTeacher();
        classRoom = newClassRoom(8, 30, teacher.id());
        student = newStudent(classRoom);
        parent = newGuardian(student.id());
        term = newTerm();
        subject = newSubject(teacher);
        enrollment = enroll(student.id(), subject, term);
        setPolicy(5, 5, null);
    }

    @AfterEach
    void restoreDefaultPolicy() {
        setPolicy(5, 5, null);
    }

    @Test
    void parentsHearOfAnAbsenceOnceADayAndOfAThresholdOnceATerm() {
        setPolicy(2, null, null);
        long secondEnrollment = enroll(student.id(), newSubject(teacher), term);

        admin.post("/api/attendances", mark(enrollment, today, "ABSENT")).ok();
        admin.post("/api/attendances", mark(secondEnrollment, today, "ABSENT")).ok();
        admin.post("/api/attendances", mark(enrollment, today.minusDays(1), "ABSENT")).ok();
        // Old registers do not send absence messages.
        admin.post("/api/attendances", mark(enrollment, today.minusDays(20), "ABSENT")).ok();

        assertThat(notificationsOf(parent, "ABSENCE_RECORDED")).isEqualTo(2);
        assertThat(notificationsOf(parent, "ATTENDANCE_THRESHOLD")).isEqualTo(1);
        assertThat(notificationsOf(teacher, "ATTENDANCE_THRESHOLD")).isEqualTo(1);
        assertThat(notificationsOf(student, "ABSENCE_RECORDED")).isZero();
    }

    @Test
    void simultaneousAbsencesSendOneMessage() {
        List<Long> enrollments = new java.util.ArrayList<>(List.of(enrollment));
        for (int i = 0; i < 3; i++) {
            enrollments.add(enroll(student.id(), newSubject(teacher), term));
        }

        List<ApiClient.Response> responses = inParallel(enrollments.size(),
                i -> admin.post("/api/attendances", mark(enrollments.get(i), today, "ABSENT")));

        assertThat(count(responses, 200)).isEqualTo(4);
        assertThat(notificationsOf(parent, "ABSENCE_RECORDED")).isEqualTo(1);
    }

    @Test
    void aCorrectionChangesTheRecordOnlyWhenApprovedAndLeavesAHistory() {
        long attendance = admin.post("/api/attendances", mark(enrollment, today, "ABSENT")).id();
        Map<String, Object> ask = Map.of("attendanceId", attendance, "requestedStatus", "PRESENT",
                "reason", "I was in the room");

        Person stranger = newStudent(classRoom);
        stranger.api().post("/api/attendance-corrections", ask).expect(403);
        long correction = parent.api().post("/api/attendance-corrections", ask).id();
        student.api().post("/api/attendance-corrections", ask).expect(409);
        stranger.api().get("/api/attendance-corrections/" + correction).expect(403);
        assertThat(stranger.api().get("/api/attendance-corrections").ok().body().get("data")).isEmpty();
        student.api().patch("/api/attendance-corrections/" + correction + "/approve", Map.of()).expect(403);
        newTeacher().api().patch("/api/attendance-corrections/" + correction + "/approve", Map.of()).expect(403);
        assertThat(status(attendance)).isEqualTo("ABSENT");
        assertThat(teacher.api().get("/api/attendance-corrections?status=PENDING").ok().body().get("data"))
                .extracting(item -> item.get("id").asLong()).contains(correction);

        List<ApiClient.Response> decisions = inParallel(4, i -> teacher.api()
                .patch("/api/attendance-corrections/" + correction + "/approve", Map.of("note", "Agreed")));

        assertThat(count(decisions, 200)).isEqualTo(1);
        assertThat(count(decisions, 409)).isEqualTo(3);
        assertThat(status(attendance)).isEqualTo("PRESENT");
        JsonNode history = admin.get("/api/attendances/" + attendance + "/history").ok().body();
        assertThat(history).hasSize(1);
        assertThat(history.get(0).get("action").asString()).isEqualTo("CORRECTED");
        assertThat(history.get(0).get("oldStatus").asString()).isEqualTo("ABSENT");
        assertThat(notificationsOf(parent, "ATTENDANCE_CORRECTION")).isEqualTo(1);
    }

    @Test
    void aRequestIsRefusedWhenItIsPointlessOrOutOfDate() {
        long attendance = admin.post("/api/attendances", mark(enrollment, today, "ABSENT")).id();
        student.api().post("/api/attendance-corrections", correction(attendance, "ABSENT")).expect(400);
        student.api().post("/api/attendance-corrections", correction(attendance, "EXCUSED")).expect(400);
        long request = student.api().post("/api/attendance-corrections", correction(attendance, "PRESENT")).id();

        admin.put("/api/attendances/" + attendance, mark(enrollment, today, "LATE")).ok();

        admin.patch("/api/attendance-corrections/" + request + "/approve", Map.of()).expect(409);
        assertThat(status(attendance)).isEqualTo("LATE");
        student.api().patch("/api/attendance-corrections/" + request + "/cancel", Map.of()).ok();
    }

    @Test
    void teachersCannotApproveTheirOwnRequestOrEditPastTheWindow() {
        setPolicy(5, 5, 3);
        long old = admin.post("/api/attendances", mark(enrollment, today.minusDays(10), "ABSENT")).id();

        teacher.api().put("/api/attendances/" + old, mark(enrollment, today.minusDays(10), "PRESENT")).expect(409);
        long request = teacher.api().post("/api/attendance-corrections", correction(old, "PRESENT")).id();
        teacher.api().patch("/api/attendance-corrections/" + request + "/approve", Map.of()).expect(403);
        admin.patch("/api/attendance-corrections/" + request + "/approve", Map.of()).ok();

        // A deleted record cancels what was waiting but keeps both histories.
        long second = student.api().post("/api/attendance-corrections", correction(old, "LATE")).id();
        admin.delete("/api/attendances/" + old).ok();
        assertThat(admin.get("/api/attendance-corrections/" + second).ok().body().get("status").asString())
                .isEqualTo("CANCELLED");
        assertThat(admin.get("/api/attendances/" + old + "/history").ok().body()).hasSize(2);
        teacher.api().get("/api/attendances/" + old + "/history").expect(404);
    }

    @Test
    void summaryCalendarRiskListAndExportRespectWhoIsAsking() {
        setPolicy(1, null, null);
        admin.post("/api/attendances", mark(enrollment, today, "ABSENT")).ok();
        admin.post("/api/attendances", mark(enrollment, today.minusDays(1), "PRESENT")).ok();
        String base = "/api/students/" + student.id() + "/attendance";

        JsonNode summary = student.api()
                .get(base + "/summary?from=" + today.minusDays(5) + "&to=" + today).ok().body();
        assertThat(summary.get("totals").get("total").asInt()).isEqualTo(2);
        assertThat(summary.get("totals").get("presentRate").asDouble()).isEqualTo(50.0);
        assertThat(summary.get("subjects")).hasSize(1);
        parent.api().get(base + "/calendar?month=" + YearMonth.from(today)).ok();
        assertThat(parent.api().get(base + "/calendar?month=" + YearMonth.from(today)).text())
                .contains(today.toString());
        newStudent(classRoom).api().get(base + "/summary").expect(403);
        newTeacher().api().get(base + "/summary?from=" + today + "&to=" + today).expect(403);

        String atRisk = "/api/attendance-reports/at-risk?termId=" + term;
        assertThat(teacher.api().get(atRisk).ok().body())
                .extracting(item -> item.get("studentId").asLong()).containsExactly(student.id());
        assertThat(newTeacher().api().get(atRisk).ok().body()).isEmpty();
        student.api().get(atRisk).expect(403);

        String export = "/api/attendance-reports/export?classRoomId=" + classRoom + "&from="
                + today.minusDays(5) + "&to=" + today;
        ApiClient.Response file = teacher.api().get(export).expect(200);
        assertThat(file.header("Content-Type")).startsWith("text/csv");
        assertThat(file.header("Content-Disposition")).contains("attachment");
        assertThat(file.text().lines()).hasSize(3);
        newTeacher().api().get(export).expect(403);
        admin.get("/api/attendance-reports/export?classRoomId=" + classRoom + "&from="
                + today.minusDays(400) + "&to=" + today).expect(400);
    }

    @Test
    void onlyAnAdministratorChangesTheRules() {
        Map<String, Object> rules = Map.of("notifyOnAbsence", true);
        teacher.api().put("/api/attendance-policy", rules).expect(403);
        student.api().get("/api/attendance-policy").expect(403);
        admin.put("/api/attendance-policy", Map.of("notifyOnAbsence", true, "absenceThreshold", 0)).expect(400);
        teacher.api().get("/api/attendance-policy").ok();
    }

    private void setPolicy(Integer absences, Integer lates, Integer window) {
        Map<String, Object> rules = new java.util.HashMap<>(Map.of("notifyOnAbsence", true));
        rules.put("absenceThreshold", absences);
        rules.put("lateThreshold", lates);
        rules.put("teacherEditWindowDays", window);
        admin.put("/api/attendance-policy", rules).expect(200);
    }

    private Map<String, Object> mark(long enrollmentId, LocalDate date, String status) {
        return Map.of("enrollmentId", enrollmentId, "attendanceDate", date.toString(), "status", status);
    }

    private Map<String, Object> correction(long attendanceId, String status) {
        return Map.of("attendanceId", attendanceId, "requestedStatus", status, "reason", "Please check");
    }

    private String status(long attendanceId) {
        return admin.get("/api/attendances/" + attendanceId).ok().body().get("status").asString();
    }

    private long notificationsOf(Person person, String type) {
        return person.api().get("/api/notifications?size=100").ok().text()
                .split("\"" + type + "\"", -1).length - 1;
    }
}
