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

/**
 * Calls every read endpoint as every role against a school that has one of
 * everything. Guards against server errors that unit tests with mocks cannot
 * see, such as data loaded after the database session has closed.
 */
class ApiReadSmokeTest extends ApiTestBase {

    @Test
    void everyReadEndpointAnswersForEveryRole() {
        Person teacher = newTeacher();
        long classRoom = newClassRoom(7, 30, teacher.id());
        long subject = newSubject(teacher);
        long term = newTerm();
        admin.patch("/api/terms/" + term + "/activate", null).expect(200);
        admin.patch("/api/terms/" + term + "/open-registration", null).expect(200);
        Person student = newStudent(classRoom);
        Person parent = newGuardian(student.id());
        long enrollment = enroll(student.id(), subject, term);
        String today = LocalDate.now().toString();

        long timetable = admin.post("/api/timetables", Map.of(
                "title", "Lesson", "dayOfWeek", DayOfWeek.MONDAY.name(), "startTime", "08:00", "endTime", "09:00",
                "room", unique("R"), "classRoomId", classRoom, "subjectId", subject, "teacherId", teacher.id())).id();
        long attendance = teacher.api().post("/api/attendances",
                Map.of("enrollmentId", enrollment, "attendanceDate", today, "status", "PRESENT")).id();
        long grade = teacher.api().post("/api/grades",
                Map.of("enrollmentId", enrollment, "examType", "MIDTERM", "score", 80, "examDate", today)).id();
        long assignment = teacher.api().post("/api/assignments", Map.of(
                "subjectId", subject, "teacherId", teacher.id(), "title", "Homework",
                "dueDate", LocalDate.now().plusDays(7).toString())).id();
        student.api().post("/api/assignments/" + assignment + "/submissions", Map.of("content", "Done")).ok();
        long examPeriod = admin.post("/api/exam-periods", Map.of(
                "termId", term, "examType", "FINAL", "name", "Finals",
                "startDate", today, "endDate", today)).id();
        long holiday = admin.post("/api/holidays", Map.of("name", unique("Holiday"),
                "startDate", LocalDate.now().plusDays(200).toString(),
                "endDate", LocalDate.now().plusDays(201).toString())).id();
        long fee = admin.post("/api/fee-structures", Map.of(
                "gradeLevel", 7, "termId", term, "description", unique("Tuition"), "amount", "100.00")).id();
        long invoice = newInvoice(student.id(), "100.00");
        admin.post("/api/invoices/" + invoice + "/payments",
                Map.of("amount", "10.00", "paidDate", today, "method", "CASH")).ok();
        admin.post("/api/invoices/" + invoice + "/adjustments",
                Map.of("type", "DISCOUNT", "amount", "5.00", "reason", "Sibling discount")).ok();
        long announcement = admin.post("/api/announcements", Map.of(
                "title", "Notice", "body", "Hello", "audience", "EVERYONE")).id();
        student.api().post("/api/leave-requests", Map.of(
                "startDate", LocalDate.now().plusDays(1).toString(),
                "endDate", LocalDate.now().plusDays(2).toString(), "reason", "Family trip")).ok();
        parent.api().post("/api/absence-excuses", Map.of(
                "studentId", student.id(), "startDate", today, "endDate", today, "reason", "Unwell")).ok();
        long conversation = parent.api().post("/api/conversations", Map.of(
                "studentId", student.id(), "teacherId", teacher.id(), "subject", "Question", "body", "Hi")).id();
        student.api().post("/api/check-ins/check-in", null).ok();

        List<String> paths = new ArrayList<>(List.of(
                "/api/absence-excuses", "/api/absence-excuses/me",
                "/api/announcements", "/api/announcements/me", "/api/announcements/" + announcement,
                "/api/assignments", "/api/assignments/" + assignment,
                "/api/assignments/" + assignment + "/submissions",
                "/api/attendances", "/api/attendances/" + attendance,
                "/api/check-ins", "/api/check-ins/me",
                "/api/classrooms", "/api/classrooms/" + classRoom,
                "/api/admin/dashboard",
                "/api/enrollments", "/api/enrollments/" + enrollment,
                "/api/exam-periods", "/api/exam-periods?termId=" + term, "/api/exam-periods/" + examPeriod,
                "/api/fee-structures", "/api/fee-structures/" + fee,
                "/api/grades", "/api/grades/" + grade,
                "/api/guardians", "/api/guardians/" + parent.id(), "/api/parents/me",
                "/api/holidays", "/api/holidays/" + holiday,
                "/api/invoices", "/api/invoices/" + invoice,
                "/api/invoices/" + invoice + "/adjustments", "/api/invoices/" + invoice + "/payments",
                "/api/leave-requests", "/api/leave-requests/me",
                "/api/conversations", "/api/conversations/contacts",
                "/api/conversations/contacts?studentId=" + student.id(),
                "/api/conversations/" + conversation + "/messages",
                "/api/notifications",
                "/api/reports/class-performance", "/api/reports/class-performance?classroomId=" + classRoom,
                "/api/reports/attendance-summary?from=" + today + "&to=" + today,
                "/api/students", "/api/students/me", "/api/students/me/report-card?termId=" + term,
                "/api/students/" + student.id(), "/api/students/" + student.id() + "/report-card?termId=" + term,
                "/subjects/available", "/subjects", "/subjects/" + subject,
                "/api/teachers", "/api/teachers/me", "/api/teachers/" + teacher.id(),
                "/api/terms", "/api/terms/current", "/api/terms/" + term,
                "/api/timetables", "/api/timetables/" + timetable,
                "/api/timetables/teacher/" + teacher.id(), "/api/timetables/classroom/" + classRoom));

        List<String> serverErrors = new ArrayList<>();
        Map<String, ApiClient> callers = Map.of(
                "admin", admin, "teacher", teacher.api(), "student", student.api(), "parent", parent.api(),
                "anonymous", anonymous);
        Map<String, Integer> answered = new java.util.HashMap<>();
        callers.forEach((role, api) -> {
            for (String path : paths) {
                ApiClient.Response response = api.get(path);
                if (response.status() >= 500) {
                    serverErrors.add(role + " " + path + " -> " + response.status());
                }
                if (response.status() == 200) {
                    answered.merge(role, 1, Integer::sum);
                }
                if (role.equals("anonymous")) {
                    assertThat(response.status()).as(path).isEqualTo(401);
                }
            }
        });

        assertThat(serverErrors).isEmpty();
        // A floor per role, so a change that silently locks a role out is noticed.
        assertThat(answered.get("admin")).isGreaterThanOrEqualTo(45);
        assertThat(answered.get("teacher")).isGreaterThanOrEqualTo(25);
        assertThat(answered.get("student")).isGreaterThanOrEqualTo(25);
        assertThat(answered.get("parent")).isGreaterThanOrEqualTo(15);
        System.out.println("Read endpoints answered with 200, per role: " + answered);
    }
}
