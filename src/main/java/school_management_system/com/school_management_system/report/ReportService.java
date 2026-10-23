package school_management_system.com.school_management_system.report;

import java.time.LocalDate;

import org.springframework.security.access.prepost.PreAuthorize;

public interface ReportService {

    @PreAuthorize("hasRole('ADMIN')")
    ClassPerformanceResponse getClassPerformance(Long classRoomId);

    @PreAuthorize("hasRole('ADMIN')")
    AttendanceSummaryResponse getAttendanceSummary(LocalDate from, LocalDate to);
}
