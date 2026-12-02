package school_management_system.com.school_management_system.academicyear;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import school_management_system.com.school_management_system.enrollment.TermSummary;

public record AcademicYearResponse(
        Long id,
        String name,
        LocalDate startDate,
        LocalDate endDate,
        AcademicYearStatus status,
        LocalDateTime closedAt,
        List<TermSummary> terms) {
}
