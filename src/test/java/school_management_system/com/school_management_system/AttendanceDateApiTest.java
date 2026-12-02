package school_management_system.com.school_management_system;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import school_management_system.com.school_management_system.support.ApiTestBase;

/** Regression tests for audit finding M4: attendance only exists for days that could have had a lesson. */
class AttendanceDateApiTest extends ApiTestBase {

    private static Map<String, Object> mark(long enrollment, LocalDate date) {
        return Map.of("enrollmentId", enrollment, "attendanceDate", date.toString(), "status", "PRESENT");
    }

    @Test
    void m4_futureHolidayAndOutOfTermDatesAreRejected() {
        Person student = newStudent(newClassRoom(8, 30, null));
        long enrollment = enroll(student.id(), newSubject(), newTerm());
        LocalDate today = LocalDate.now();
        LocalDate holiday = today.minusDays(50);
        long holidayId = admin.post("/api/holidays", Map.of("name", unique("Holiday"),
                "startDate", holiday.toString(), "endDate", holiday.toString())).id();
        try {
            admin.post("/api/attendances", mark(enrollment, today.plusDays(1))).expect(400);
            admin.post("/api/attendances", mark(enrollment, today.minusDays(90))).expect(400);
            admin.post("/api/attendances", mark(enrollment, holiday)).expect(400);
            // The bulk route applies the same rules.
            admin.post("/api/attendances/bulk", Map.of("attendanceDate", holiday.toString(),
                    "entries", List.of(Map.of("enrollmentId", enrollment, "status", "PRESENT")))).expect(400);

            long attendance = admin.post("/api/attendances", mark(enrollment, today.minusDays(1))).id();
            // Editing a record cannot move it onto a forbidden day either.
            admin.put("/api/attendances/" + attendance, mark(enrollment, today.plusDays(1))).expect(400);
            admin.post("/api/attendances", mark(enrollment, today.minusDays(1))).expect(409);
        } finally {
            admin.delete("/api/holidays/" + holidayId);
        }
    }
}
