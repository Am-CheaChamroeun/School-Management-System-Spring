package school_management_system.com.school_management_system.admission;

import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import school_management_system.com.school_management_system.common.response.PageResponse;

@RestController
@RequestMapping("api/admissions")
public class AdmissionController {

    private final AdmissionService admissionService;

    public AdmissionController(AdmissionService admissionService) {
        this.admissionService = admissionService;
    }

    @Operation(summary = "Record an application for admission")
    @PostMapping
    public AdmissionResponse create(@Valid @RequestBody AdmissionRequest request) {
        return admissionService.create(request);
    }

    @Operation(summary = "List applications, optionally by status")
    @GetMapping
    public PageResponse<AdmissionResponse> getAll(
            @RequestParam(required = false) AdmissionStatus status,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return admissionService.getAll(status, page, size);
    }

    @Operation(summary = "View one application")
    @GetMapping("/{id}")
    public AdmissionResponse getById(@PathVariable Long id) {
        return admissionService.getById(id);
    }

    @Operation(summary = "SUBMITTED to UNDER_REVIEW")
    @PatchMapping("/{id}/review")
    public AdmissionResponse startReview(@PathVariable Long id) {
        return admissionService.startReview(id);
    }

    @Operation(summary = "Accept an undecided application")
    @PatchMapping("/{id}/accept")
    public AdmissionResponse accept(@PathVariable Long id, @Valid @RequestBody DecisionRequest request) {
        return admissionService.accept(id, request);
    }

    @Operation(summary = "Reject an undecided application")
    @PatchMapping("/{id}/reject")
    public AdmissionResponse reject(@PathVariable Long id, @Valid @RequestBody DecisionRequest request) {
        return admissionService.reject(id, request);
    }

    @Operation(summary = "The applicant gave up their place")
    @PatchMapping("/{id}/withdraw")
    public AdmissionResponse withdraw(@PathVariable Long id, @Valid @RequestBody DecisionRequest request) {
        return admissionService.withdraw(id, request);
    }

    @Operation(summary = "Create the student record from an accepted application")
    @PostMapping("/{id}/enroll")
    public AdmissionResponse enroll(@PathVariable Long id, @Valid @RequestBody EnrollApplicantRequest request) {
        return admissionService.enroll(id, request);
    }
}
