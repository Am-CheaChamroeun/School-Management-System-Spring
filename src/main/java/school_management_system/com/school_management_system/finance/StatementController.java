package school_management_system.com.school_management_system.finance;

import java.time.LocalDate;

import io.swagger.v3.oas.annotations.Operation;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import school_management_system.com.school_management_system.common.export.Downloads;

@RestController
@RequestMapping("api")
public class StatementController {

    private final StatementService statementService;

    public StatementController(StatementService statementService) {
        this.statementService = statementService;
    }

    @Operation(summary = "A receipt as a PDF file")
    @GetMapping(value = "/invoices/{invoiceId}/payments/{paymentId}/receipt", produces = "application/pdf")
    public ResponseEntity<byte[]> getReceipt(@PathVariable Long invoiceId, @PathVariable Long paymentId) {
        return Downloads.pdf(statementService.getReceiptPdf(invoiceId, paymentId), "receipt-" + paymentId + ".pdf");
    }

    @Operation(summary = "A student's account: charges, payments and running balance")
    @GetMapping("/students/{studentId}/statement")
    public Statement getStatement(
            @PathVariable Long studentId,
            @RequestParam(required = false) LocalDate from,
            @RequestParam(required = false) LocalDate to) {
        return statementService.getStatement(studentId, from, to);
    }

    @Operation(summary = "The account statement as a PDF file")
    @GetMapping(value = "/students/{studentId}/statement/pdf", produces = "application/pdf")
    public ResponseEntity<byte[]> getStatementPdf(
            @PathVariable Long studentId,
            @RequestParam(required = false) LocalDate from,
            @RequestParam(required = false) LocalDate to) {
        return Downloads.pdf(statementService.getStatementPdf(studentId, from, to),
                "statement-" + studentId + ".pdf");
    }
}
