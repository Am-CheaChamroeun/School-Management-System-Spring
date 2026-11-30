package school_management_system.com.school_management_system;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import school_management_system.com.school_management_system.common.exception.GlobalExceptionHandler;
import school_management_system.com.school_management_system.support.ApiClient;
import school_management_system.com.school_management_system.support.ApiTestBase;

/** Regression tests for audit findings H12, M1, M2 and M7: mistakes by callers are never 500s. */
@ExtendWith(OutputCaptureExtension.class)
class ApiErrorHandlingTest extends ApiTestBase {

    @Test
    void h12_unexpectedErrorsAreLoggedAndTraceableByRequestId(CapturedOutput output) {
        new GlobalExceptionHandler().handleUnexpected(new IllegalStateException("boom-for-the-log"));

        assertThat(output.getAll()).contains("boom-for-the-log").contains("ERROR");

        ApiClient.Response response = admin.get("/api/students/999999999",
                Map.of("X-Request-Id", "trace-me-12345678")).expect(404);
        assertThat(response.header("X-Request-Id")).isEqualTo("trace-me-12345678");
        assertThat(response.body().get("requestId").asString()).isEqualTo("trace-me-12345678");
    }

    @Test
    void m1_brokenRequestsGetAClientError() {
        admin.postRaw("/api/students", "{not json").expect(400);
        admin.get("/api/students?page=0").expect(400);
        admin.get("/api/students/abc").expect(400);
        admin.get("/api/students?status=NOPE").expect(400);
        admin.get("/api/no-such-route").expect(404);
        admin.delete("/api/admin/dashboard").expect(405);
        admin.get("/api/reports/attendance-summary").expect(400);
    }

    @Test
    void m2_databaseRuleViolationsAreConflictsOrBadRequests() {
        Person student = newStudent(null);
        admin.post("/api/students", Map.of("firstName", "A", "lastName", "B", "email", student.email())).expect(409);
        admin.post("/api/students", Map.of("firstName", "x".repeat(500), "lastName", "B",
                "email", unique("long") + "@test.invalid")).expect(400);

        Person teacher = newTeacher();
        long subject = newSubject(teacher);
        long enrollment = enroll(student.id(), subject, newTerm());
        admin.delete("/api/students/" + student.id()).expect(409);

        Map<String, Object> attendance = Map.of("enrollmentId", enrollment,
                "attendanceDate", LocalDate.now().toString(), "status", "PRESENT");
        admin.post("/api/attendances", attendance).ok();
        admin.post("/api/attendances", attendance).expect(409);
    }

    @Test
    void m7_pageSizeIsBounded() {
        admin.get("/api/students?size=100").expect(200);
        admin.get("/api/students?size=101").expect(400);
        admin.get("/api/students?size=100000").expect(400);
        admin.get("/api/students?size=0").expect(400);
    }
}
