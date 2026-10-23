package school_management_system.com.school_management_system.report;

import java.time.LocalDate;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("api/reports")
public class ReportController {

    private final ReportService reportService;

    public ReportController(ReportService reportService) {
        this.reportService = reportService;
    }

    @GetMapping("/class-performance")
    public ClassPerformanceResponse getClassPerformance(@RequestParam Long classroomId) {
        return reportService.getClassPerformance(classroomId);
    }

    @GetMapping("/attendance-summary")
    public AttendanceSummaryResponse getAttendanceSummary(
            @RequestParam LocalDate from,
            @RequestParam LocalDate to) {
        return reportService.getAttendanceSummary(from, to);
    }
}
