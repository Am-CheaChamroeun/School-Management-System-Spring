package school_management_system.com.school_management_system.attendancesummary;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import school_management_system.com.school_management_system.common.export.Downloads;

@RestController
@RequestMapping("api")
public class AttendanceSummaryController {

    private final AttendanceSummaryService summaryService;

    public AttendanceSummaryController(AttendanceSummaryService summaryService) {
        this.summaryService = summaryService;
    }

    @Operation(summary = "A student's attendance totals, overall and by subject")
    @GetMapping("/students/{studentId}/attendance/summary")
    public StudentAttendanceSummary getSummary(
            @PathVariable Long studentId,
            @RequestParam(required = false) LocalDate from,
            @RequestParam(required = false) LocalDate to) {
        return summaryService.getSummary(studentId, from, to);
    }

    @Operation(summary = "A month of a student's attendance and holidays")
    @GetMapping("/students/{studentId}/attendance/calendar")
    public AttendanceCalendar getCalendar(
            @PathVariable Long studentId,
            @Parameter(example = "2026-11") @RequestParam YearMonth month) {
        return summaryService.getCalendar(studentId, month);
    }

    @Operation(summary = "Students at or over an absence or lateness threshold in a term")
    @GetMapping("/attendance-reports/at-risk")
    public List<AtRiskStudent> getAtRisk(@RequestParam Long termId) {
        return summaryService.getAtRisk(termId);
    }

    @Operation(summary = "A classroom's attendance as a CSV file")
    @GetMapping(value = "/attendance-reports/export", produces = "text/csv")
    public ResponseEntity<byte[]> export(
            @RequestParam Long classRoomId, @RequestParam LocalDate from, @RequestParam LocalDate to) {
        return Downloads.csv(summaryService.exportClassRoom(classRoomId, from, to),
                "attendance-" + classRoomId + "-" + from + "-" + to + ".csv");
    }
}
