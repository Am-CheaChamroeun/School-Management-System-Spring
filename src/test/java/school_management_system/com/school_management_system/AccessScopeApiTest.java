package school_management_system.com.school_management_system;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import school_management_system.com.school_management_system.support.ApiClient;
import school_management_system.com.school_management_system.support.ApiTestBase;
import tools.jackson.databind.JsonNode;

/**
 * Two teachers of the same subject, each with their own class. Regression tests
 * for audit findings C1, C2, C3, H2, M13, M14, M18 and L1.
 */
class AccessScopeApiTest extends ApiTestBase {

    private Person ownTeacher;
    private Person otherTeacher;
    private Person ownStudent;
    private Person otherStudent;
    private long subject;
    private long term;
    private long ownClass;
    private long ownEnrollment;
    private long otherEnrollment;
    private final String today = LocalDate.now().toString();

    @BeforeEach
    void school() {
        ownTeacher = newTeacher();
        otherTeacher = newTeacher();
        subject = newSubject(ownTeacher, otherTeacher);
        term = newTerm();
        ownClass = newClassRoom(7, 30, ownTeacher.id());
        long otherClass = newClassRoom(7, 30, otherTeacher.id());
        ownStudent = newStudent(ownClass);
        otherStudent = newStudent(otherClass);
        ownEnrollment = enroll(ownStudent.id(), subject, term);
        otherEnrollment = enroll(otherStudent.id(), subject, term);
    }

    private Map<String, Object> grade(long enrollment, int score) {
        return Map.of("enrollmentId", enrollment, "examType", "QUIZ", "score", score, "examDate", today);
    }

    private Map<String, Object> attendance(long enrollment, String status) {
        return Map.of("enrollmentId", enrollment, "attendanceDate", today, "status", status);
    }

    private static List<Long> ids(ApiClient.Response response) {
        JsonNode data = response.expect(200).body().get("data");
        List<Long> ids = new java.util.ArrayList<>();
        data.forEach(item -> ids.add(item.get("id").asLong()));
        return ids;
    }

    @Test
    void c1_teacherCannotOverwriteAnotherTeachersGrade() {
        long theirs = otherTeacher.api().post("/api/grades", grade(otherEnrollment, 90)).id();

        // Naming an enrollment of their own used to be enough to get past the check.
        ownTeacher.api().put("/api/grades/" + theirs, grade(ownEnrollment, 1)).expect(403);
        ownTeacher.api().put("/api/grades/" + theirs, grade(otherEnrollment, 1)).expect(403);
        ownTeacher.api().delete("/api/grades/" + theirs).expect(403);
        ownTeacher.api().get("/api/grades/" + theirs).expect(403);

        JsonNode stored = admin.get("/api/grades/" + theirs).expect(200).body();
        assertThat(stored.get("score").asInt()).isEqualTo(90);
    }

    @Test
    void c1_gradeCannotBeMovedToAnotherEnrollment() {
        long mine = ownTeacher.api().post("/api/grades", grade(ownEnrollment, 70)).id();

        admin.put("/api/grades/" + mine, grade(otherEnrollment, 70)).expect(400);
    }

    @Test
    void c2_teacherCannotOverwriteAnotherTeachersAttendance() {
        long theirs = otherTeacher.api().post("/api/attendances", attendance(otherEnrollment, "PRESENT")).id();

        ownTeacher.api().put("/api/attendances/" + theirs, attendance(ownEnrollment, "ABSENT")).expect(403);
        ownTeacher.api().delete("/api/attendances/" + theirs).expect(403);

        assertThat(admin.get("/api/attendances/" + theirs).expect(200).body().get("status").asString())
                .isEqualTo("PRESENT");
    }

    @Test
    void c3_teacherCannotTakeOverAnotherTeachersAssignment() {
        long theirs = otherTeacher.api().post("/api/assignments", Map.of("subjectId", subject,
                "teacherId", otherTeacher.id(), "title", "Theirs", "dueDate", today)).id();

        ownTeacher.api().put("/api/assignments/" + theirs, Map.of("subjectId", subject,
                "teacherId", ownTeacher.id(), "title", "Mine now", "dueDate", today)).expect(403);

        assertThat(admin.get("/api/assignments/" + theirs).expect(200).body().get("title").asString())
                .isEqualTo("Theirs");
    }

    @Test
    void h2_studentNeedsAnActiveEnrollmentToSubmit() {
        long assignment = ownTeacher.api().post("/api/assignments", Map.of("subjectId", subject,
                "teacherId", ownTeacher.id(), "title", "Essay", "dueDate", today)).id();
        String submissions = "/api/assignments/" + assignment + "/submissions";

        newStudent(ownClass).api().post(submissions, Map.of("content", "Not enrolled")).expect(403);
        ownStudent.api().post(submissions, Map.of("content", "Enrolled")).ok();
    }

    @Test
    void m13_teacherCannotGradeOrReportOnAnotherClass() {
        ownTeacher.api().post("/api/grades", grade(otherEnrollment, 50)).expect(403);
        ownTeacher.api().post("/api/attendances", attendance(otherEnrollment, "ABSENT")).expect(403);
        ownTeacher.api().get("/api/students/" + otherStudent.id() + "/report-card?termId=" + term).expect(403);
        ownTeacher.api().get("/api/students/" + ownStudent.id() + "/report-card?termId=" + term).expect(200);
    }

    @Test
    void m13_aTimetableSlotGivesASubjectTeacherAccessToThatClassOnly() {
        long visitingClass = newClassRoom(8, 30, null);
        Person pupil = newStudent(visitingClass);
        long enrollment = enroll(pupil.id(), subject, term);
        ownTeacher.api().post("/api/grades", grade(enrollment, 60)).expect(403);

        admin.post("/api/timetables", Map.of("title", "Lesson", "dayOfWeek", DayOfWeek.TUESDAY.name(),
                "startTime", "10:00", "endTime", "11:00", "classRoomId", visitingClass,
                "subjectId", subject, "teacherId", ownTeacher.id())).ok();

        ownTeacher.api().post("/api/grades", grade(enrollment, 60)).ok();
        // Teaching a subject is not the same as being the homeroom teacher.
        ownTeacher.api().get("/api/students/" + pupil.id() + "/report-card?termId=" + term).expect(403);
    }

    @Test
    void m18_teacherReadsOnlyTheirOwnStudentsRecords() {
        Person ownParent = newGuardian(ownStudent.id(), otherStudent.id());
        Person otherParent = newGuardian(otherStudent.id());
        ApiClient teacher = ownTeacher.api();
        otherTeacher.api().post("/api/grades", grade(otherEnrollment, 90)).ok();

        assertThat(ids(teacher.get("/api/students?size=100"))).containsExactly(ownStudent.id());
        teacher.get("/api/students/" + ownStudent.id()).expect(200);
        teacher.get("/api/students/" + otherStudent.id()).expect(403);

        assertThat(ids(teacher.get("/api/enrollments?size=100"))).containsExactly(ownEnrollment);
        teacher.get("/api/enrollments/" + otherEnrollment).expect(403);

        assertThat(ids(teacher.get("/api/grades?size=100"))).isEmpty();
        assertThat(ids(teacher.get("/api/attendances?size=100"))).isEmpty();

        assertThat(ids(teacher.get("/api/guardians?size=100"))).containsExactly(ownParent.id());
        teacher.get("/api/guardians/" + otherParent.id()).expect(403);
        // A shared parent is visible, but not their child in somebody else's class.
        JsonNode children = teacher.get("/api/guardians/" + ownParent.id()).expect(200).body().get("students");
        assertThat(children.size()).isEqualTo(1);
        assertThat(children.get(0).get("id").asLong()).isEqualTo(ownStudent.id());
    }

    @Test
    void m18_teacherWithNoClassesSeesNoStudents() {
        ApiClient unassigned = newTeacher().api();

        assertThat(ids(unassigned.get("/api/students?size=100"))).isEmpty();
        assertThat(ids(unassigned.get("/api/enrollments?size=100"))).isEmpty();
        assertThat(ids(unassigned.get("/api/guardians?size=100"))).isEmpty();
        assertThat(ids(unassigned.get("/api/conversations?size=100"))).isEmpty();
    }

    @Test
    void m14_unlinkedGuardianAndFormerTeacherLoseTheConversation() {
        Person parent = newGuardian(ownStudent.id());
        long conversation = parent.api().post("/api/conversations", Map.of("studentId", ownStudent.id(),
                "teacherId", ownTeacher.id(), "subject", "Reading", "body", "Hello")).id();
        String messages = "/api/conversations/" + conversation + "/messages";
        ownTeacher.api().get(messages).expect(200);

        // The class gets a new homeroom teacher.
        admin.put("/api/classrooms/" + ownClass, Map.of("name", unique("Room"), "gradeLevel", 7,
                "capacity", 30, "teacherId", otherTeacher.id())).expect(200);
        ownTeacher.api().get(messages).expect(404);
        assertThat(ids(ownTeacher.api().get("/api/conversations"))).isEmpty();
        parent.api().post(messages, Map.of("body", "Are you there?")).expect(409);
        parent.api().get(messages).expect(200);

        // The guardian is unlinked from this child.
        long sibling = newStudent(null).id();
        admin.put("/api/guardians/" + parent.id() + "/students", Map.of("studentIds", List.of(sibling))).expect(200);
        parent.api().get(messages).expect(404);
        assertThat(ids(parent.api().get("/api/conversations"))).isEmpty();
        admin.get(messages).expect(200);
    }

    @Test
    void l1_familiesDoNotSeeTeachersPersonalContactDetails() {
        String path = "/api/teachers/" + ownTeacher.id();
        for (ApiClient family : List.of(ownStudent.api(), newGuardian(ownStudent.id()).api())) {
            JsonNode body = family.get(path).expect(200).body();
            assertThat(body.get("email").isNull()).isTrue();
            assertThat(body.get("phoneNumber").isNull()).isTrue();
            assertThat(family.get("/api/teachers?size=100").expect(200).text()).doesNotContain(ownTeacher.email());
        }
        assertThat(admin.get(path).expect(200).body().get("email").asString()).isEqualTo(ownTeacher.email());
        assertThat(ownTeacher.api().get("/api/teachers/me").expect(200).text()).contains(ownTeacher.email());
    }
}
