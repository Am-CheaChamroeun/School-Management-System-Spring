package school_management_system.com.school_management_system.scholarship;

import java.util.List;

import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import school_management_system.com.school_management_system.invoice.AdjustmentResponse;

@RestController
@RequestMapping("api")
public class ScholarshipController {

    private final ScholarshipService scholarshipService;

    public ScholarshipController(ScholarshipService scholarshipService) {
        this.scholarshipService = scholarshipService;
    }

    @Operation(summary = "Create a scholarship or discount")
    @PostMapping("/scholarships")
    public ScholarshipResponse create(@Valid @RequestBody ScholarshipRequest request) {
        return scholarshipService.create(request);
    }

    @Operation(summary = "Change or retire a scholarship")
    @PutMapping("/scholarships/{id}")
    public ScholarshipResponse update(@PathVariable Long id, @Valid @RequestBody ScholarshipRequest request) {
        return scholarshipService.update(id, request);
    }

    @Operation(summary = "All scholarships and discounts")
    @GetMapping("/scholarships")
    public List<ScholarshipResponse> getAll() {
        return scholarshipService.getAll();
    }

    @Operation(summary = "Award a scholarship to a student")
    @PostMapping("/students/{studentId}/scholarships")
    public AwardResponse award(@PathVariable Long studentId, @Valid @RequestBody AwardRequest request) {
        return scholarshipService.award(studentId, request);
    }

    @Operation(summary = "A student's awards")
    @GetMapping("/students/{studentId}/scholarships")
    public List<AwardResponse> getAwards(@PathVariable Long studentId) {
        return scholarshipService.getAwards(studentId);
    }

    @Operation(summary = "Revoke an award", description = "Reductions already made to invoices stay.")
    @PatchMapping("/students/{studentId}/scholarships/{awardId}/revoke")
    public AwardResponse revoke(
            @PathVariable Long studentId,
            @PathVariable Long awardId,
            @Valid @RequestBody RevokeRequest request) {
        return scholarshipService.revoke(studentId, awardId, request);
    }

    @Operation(summary = "Apply the student's awards to an existing invoice",
            description = "Safe to repeat: each award reduces an invoice only once.")
    @PostMapping("/invoices/{invoiceId}/apply-scholarships")
    public List<AdjustmentResponse> applyToInvoice(@PathVariable Long invoiceId) {
        return scholarshipService.applyToInvoice(invoiceId);
    }
}
