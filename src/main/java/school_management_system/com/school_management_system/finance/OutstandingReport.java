package school_management_system.com.school_management_system.finance;

import java.time.LocalDate;

import school_management_system.com.school_management_system.common.response.PageResponse;

public record OutstandingReport(
        LocalDate asOf, AgingBuckets totals, PageResponse<StudentBalance> students) {

    public record StudentBalance(
            Long studentId, String studentNumber, String studentName, AgingBuckets balance,
            LocalDate oldestDueDate) {
    }
}
