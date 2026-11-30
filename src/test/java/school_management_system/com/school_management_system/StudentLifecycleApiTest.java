package school_management_system.com.school_management_system;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

import school_management_system.com.school_management_system.support.ApiClient;
import school_management_system.com.school_management_system.support.ApiTestBase;
import tools.jackson.databind.JsonNode;

import static org.assertj.core.api.Assertions.assertThat;

/** Student numbers, withdrawal, transfers, history, emergency contacts and admissions. */
class StudentLifecycleApiTest extends ApiTestBase {

    @Test
    void studentsCreatedAtTheSameTimeGetDifferentNumbers() {
        var responses = inParallel(8, i -> admin.post("/api/students", Map.of(
                "firstName", "Number", "lastName", unique("Student"),
                "email", unique("number") + "@test.invalid")));

        Set<String> numbers = new HashSet<>();
        responses.forEach(response -> {
            JsonNode body = response.ok().body();
            assertThat(body.get("studentNumber").asString()).matches("STU-\\d{4}-\\d{5,}");
            assertThat(body.get("admissionDate").asString()).isEqualTo(LocalDate.now().toString());
            numbers.add(body.get("studentNumber").asString());
        });
        assertThat(numbers).hasSize(8);
    }

    @Test
    void withdrawalClosesAccessAndKeepsEveryRecord() {
        Person teacher = newTeacher();
        long classRoom = newClassRoom(5, 10, teacher.id());
        Person student = newStudent(classRoom);
        long enrollment = enroll(student.id(), newSubject(teacher), newTerm());
        long grade = admin.post("/api/grades", Map.of("enrollmentId", enrollment, "examType", "QUIZ",
                "score", 77, "examDate", LocalDate.now().minusDays(3).toString())).id();

        long finishedTerm = admin.post("/api/terms", Map.of("name", unique("Term"),
                "startDate", LocalDate.now().minusDays(300).toString(),
                "endDate", LocalDate.now().minusDays(200).toString())).id();
        long finished = enroll(student.id(), newSubject(teacher), finishedTerm);

        JsonNode history = admin.post("/api/students/" + student.id() + "/withdraw",
                Map.of("reason", "Moved abroad")).ok().body();

        assertThat(history.get("status").asString()).isEqualTo("WITHDRAWN");
        assertThat(history.get("classRooms").get(0).get("endDate").asString()).isEqualTo(LocalDate.now().toString());
        assertThat(admin.get("/api/enrollments/" + enrollment).ok().body().get("status").asString())
                .isEqualTo("DROPPED");
        // A term that had already ended was completed, not dropped.
        assertThat(admin.get("/api/enrollments/" + finished).ok().body().get("status").asString())
                .isEqualTo("COMPLETED");
        admin.get("/api/grades/" + grade).expect(200);
        assertThat(admin.get("/api/students/" + student.id()).ok().body().get("classRoom").isNull()).isTrue();
        // The account is closed, including sessions that were already open.
        student.api().get("/api/students/me").expect(401);
        anonymous.post("/api/auth/refresh", Map.of("refreshToken", student.api().refreshToken())).expect(401);
        anonymous.post("/api/auth/login", Map.of("email", student.email(), "password", PASSWORD)).expect(401);
        admin.post("/api/students/" + student.id() + "/withdraw", Map.of("reason", "Again")).expect(409);
        admin.post("/api/students/" + student.id() + "/transfer",
                Map.of("classRoomId", classRoom, "reason", "Back")).expect(409);
        admin.delete("/api/students/" + student.id()).expect(409);

        JsonNode back = admin.post("/api/students/" + student.id() + "/reactivate",
                Map.of("reason", "Returned", "classRoomId", classRoom)).ok().body();

        assertThat(back.get("status").asString()).isEqualTo("ACTIVE");
        assertThat(back.get("statusChanges").size()).isEqualTo(3);
        assertThat(back.get("classRooms").size()).isEqualTo(2);
        anonymous.signIn(student.email(), PASSWORD).get("/api/students/me").expect(200);
    }

    @Test
    void onlyOneOfSeveralWithdrawalsAtOnceSucceeds() {
        Person student = newStudent(null);

        var responses = inParallel(5, i -> admin.post("/api/students/" + student.id() + "/withdraw",
                Map.of("reason", "Leaving")));

        assertThat(count(responses, 200)).isEqualTo(1);
        assertThat(count(responses, 409)).isEqualTo(4);
    }

    @Test
    void transfersAndHomeroomChangesAreRemembered() {
        Person first = newTeacher();
        Person second = newTeacher();
        long from = newClassRoom(5, 10, first.id());
        long to = newClassRoom(5, 1, null);
        Person student = newStudent(from);
        Person other = newStudent(from);

        JsonNode history = admin.post("/api/students/" + student.id() + "/transfer",
                Map.of("classRoomId", to, "reason", "Balancing classes")).ok().body();

        assertThat(history.get("classRooms").size()).isEqualTo(2);
        assertThat(history.get("classRooms").get(0).get("endReason").asString()).isEqualTo("Balancing classes");
        assertThat(history.get("classRooms").get(1).get("endDate").isNull()).isTrue();
        admin.post("/api/students/" + student.id() + "/transfer", Map.of("classRoomId", to, "reason", "x"))
                .expect(409);
        admin.post("/api/students/" + other.id() + "/transfer", Map.of("classRoomId", to, "reason", "full"))
                .expect(409);
        admin.post("/api/students/" + student.id() + "/transfer", Map.of("classRoomId", from, "reason", "x",
                "effectiveDate", LocalDate.now().minusDays(5).toString())).expect(400);
        // A student with a past is withdrawn, not deleted.
        admin.delete("/api/students/" + student.id()).expect(409);

        admin.put("/api/classrooms/" + from, Map.of("name", unique("Room"), "gradeLevel", 5, "capacity", 10,
                "teacherId", second.id())).expect(200);

        JsonNode homeroom = admin.get("/api/classrooms/" + from + "/homeroom-history").ok().body();
        assertThat(homeroom.size()).isEqualTo(2);
        assertThat(homeroom.get(0).get("teacher").get("id").asLong()).isEqualTo(first.id());
        assertThat(homeroom.get(0).get("endDate").isNull()).isFalse();
        assertThat(homeroom.get(1).get("teacher").get("id").asLong()).isEqualTo(second.id());
        admin.delete("/api/teachers/" + first.id()).expect(409);
        admin.delete("/api/classrooms/" + from).expect(409);
    }

    @Test
    void aRecordCreatedByMistakeCanStillBeDeleted() {
        long classRoom = newClassRoom(5, 10, null);
        long student = admin.post("/api/students", Map.of("firstName", "Typo", "lastName", unique("Student"),
                "email", unique("typo") + "@test.invalid", "classRoomId", classRoom)).id();

        admin.delete("/api/students/" + student).ok();

        admin.get("/api/students/" + student).expect(404);
    }

    @Test
    void historyAndEmergencyContactsAreOnlyForPeopleConnectedToTheStudent() {
        Person student = newStudent(null);
        Person classmate = newStudent(null);
        Person parent = newGuardian(student.id());
        Person stranger = newTeacher();
        String contacts = "/api/students/" + student.id() + "/emergency-contacts";
        Map<String, Object> contact = Map.of(
                "name", "Aunt Example", "relationship", "Aunt", "phoneNumber", "000-0001");

        long contactId = admin.post(contacts, contact).id();

        assertThat(parent.api().get(contacts).ok().body().size()).isEqualTo(1);
        student.api().get(contacts).expect(200);
        student.api().get("/api/students/" + student.id() + "/history").expect(200);
        classmate.api().get(contacts).expect(403);
        classmate.api().get("/api/students/" + student.id() + "/history").expect(403);
        stranger.api().get(contacts).expect(403);
        parent.api().post(contacts, contact).expect(403);
        student.api().post("/api/students/" + student.id() + "/withdraw", Map.of("reason", "x")).expect(403);
        // One student's address cannot be used to change another's contact.
        admin.put("/api/students/" + classmate.id() + "/emergency-contacts/" + contactId, contact).expect(404);
        admin.delete(contacts + "/" + contactId).ok();
    }

    @Test
    void anAcceptedApplicantBecomesExactlyOneStudent() {
        long classRoom = newClassRoom(4, 10, null);
        long wrongGrade = newClassRoom(7, 10, null);
        String email = unique("applicant") + "@test.invalid";
        Map<String, Object> application = Map.of(
                "firstName", "Ada", "lastName", "Applicant", "email", email, "desiredGradeLevel", 4,
                "guardianName", "Parent Example", "guardianRelationship", "Mother",
                "guardianPhoneNumber", "000-0002");
        newTeacher().api().post("/api/admissions", application).expect(403);
        long id = admin.post("/api/admissions", application).id();
        admin.post("/api/admissions", application).expect(409);
        String path = "/api/admissions/" + id;

        admin.post(path + "/enroll", Map.of()).expect(409);
        admin.patch(path + "/review", null).expect(200);
        admin.patch(path + "/accept", Map.of("note", "Welcome")).expect(200);
        admin.patch(path + "/reject", Map.of()).expect(409);
        admin.post(path + "/enroll", Map.of("classRoomId", wrongGrade)).expect(400);

        var responses = inParallel(4, i -> admin.post(path + "/enroll", Map.of("classRoomId", classRoom)));

        assertThat(count(responses, 200)).isEqualTo(1);
        assertThat(count(responses, 409)).isEqualTo(3);
        ApiClient.Response enrolled = admin.get(path).ok();
        assertThat(enrolled.body().get("status").asString()).isEqualTo("ENROLLED");
        long student = enrolled.body().get("studentId").asLong();
        assertThat(admin.get("/api/students/" + student).ok().body().get("email").asString()).isEqualTo(email);
        assertThat(admin.get("/api/students/" + student + "/emergency-contacts").ok().body().get(0)
                .get("name").asString()).isEqualTo("Parent Example");
        assertThat(admin.get("/api/students/" + student + "/history").ok().body().get("classRooms").size())
                .isEqualTo(1);
        admin.post("/api/admissions", application).expect(409);
    }
}
