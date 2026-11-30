package school_management_system.com.school_management_system.installment;

import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("api/invoices/{invoiceId}/installments")
public class InstallmentController {

    private final InstallmentService installmentService;

    public InstallmentController(InstallmentService installmentService) {
        this.installmentService = installmentService;
    }

    @Operation(summary = "An invoice's installment plan and what is paid on each part")
    @GetMapping
    public InstallmentPlanResponse get(@PathVariable Long invoiceId) {
        return installmentService.get(invoiceId);
    }

    @Operation(summary = "Set or replace the installment plan", description = "The parts must add up to the invoice total.")
    @PutMapping
    public InstallmentPlanResponse replace(
            @PathVariable Long invoiceId, @Valid @RequestBody InstallmentPlanRequest request) {
        return installmentService.replace(invoiceId, request);
    }

    @Operation(summary = "Remove the installment plan")
    @DeleteMapping
    public void remove(@PathVariable Long invoiceId) {
        installmentService.remove(invoiceId);
    }
}
