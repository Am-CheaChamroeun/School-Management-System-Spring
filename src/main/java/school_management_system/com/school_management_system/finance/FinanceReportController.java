package school_management_system.com.school_management_system.finance;

import java.time.LocalDate;
import java.util.List;

import io.swagger.v3.oas.annotations.Operation;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import school_management_system.com.school_management_system.common.export.Downloads;

@RestController
@RequestMapping("api/finance")
public class FinanceReportController {

    private final FinanceReportService reportService;

    public FinanceReportController(FinanceReportService reportService) {
        this.reportService = reportService;
    }

    @Operation(summary = "Unpaid balances by student and by how late they are")
    @GetMapping("/outstanding")
    public OutstandingReport getOutstanding(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return reportService.getOutstanding(page, size);
    }

    @Operation(summary = "Unpaid balances as a CSV file")
    @GetMapping(value = "/outstanding/export", produces = "text/csv")
    public ResponseEntity<byte[]> exportOutstanding() {
        return Downloads.csv(reportService.exportOutstanding(), "outstanding-balances.csv");
    }

    @Operation(summary = "Money collected between two dates, by method and month")
    @GetMapping("/collections")
    public CollectionReport getCollections(@RequestParam LocalDate from, @RequestParam LocalDate to) {
        return reportService.getCollections(from, to);
    }

    @Operation(summary = "Payments between two dates as a CSV file")
    @GetMapping(value = "/collections/export", produces = "text/csv")
    public ResponseEntity<byte[]> exportCollections(@RequestParam LocalDate from, @RequestParam LocalDate to) {
        return Downloads.csv(reportService.exportCollections(from, to), "payments-" + from + "-" + to + ".csv");
    }

    @Operation(summary = "Billed, reduced and collected amounts between two dates")
    @GetMapping("/revenue")
    public RevenueReport getRevenue(@RequestParam LocalDate from, @RequestParam LocalDate to) {
        return reportService.getRevenue(from, to);
    }

    @Operation(summary = "Look up payments by their external reference")
    @GetMapping("/payments")
    public List<PaymentRecord> findByReference(@RequestParam String reference) {
        return reportService.findByReference(reference);
    }

    @Operation(summary = "Send due-date reminders now", description = "Each invoice due date is reminded once.")
    @PostMapping("/reminders/run")
    public ReminderResult sendReminders() {
        return new ReminderResult(reportService.sendReminders());
    }

    public record ReminderResult(int sent) {
    }
}
