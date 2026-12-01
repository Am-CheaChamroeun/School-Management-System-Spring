package school_management_system.com.school_management_system.report;

import java.time.LocalDate;

import org.springframework.security.access.prepost.PreAuthorize;

public interface ReportService {

    @PreAuthorize("hasAnyRole('ADMIN', 'TEACHER')")
    ClassPerformanceResponse getClassPerformance(Long classRoomId);

    @PreAuthorize("hasRole('ADMIN')")
    AttendanceSummaryResponse getAttendanceSummary(LocalDate from, LocalDate to);

    @PreAuthorize("hasAnyRole('ADMIN', 'TEACHER', 'PARENT')")
    byte[] generateReportCard(Long studentId, Long termId);

    @PreAuthorize("hasRole('STUDENT')")
    byte[] generateMyReportCard(Long termId);
}
