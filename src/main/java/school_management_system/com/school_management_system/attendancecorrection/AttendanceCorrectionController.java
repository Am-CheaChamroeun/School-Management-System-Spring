package school_management_system.com.school_management_system.attendancecorrection;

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
@RequestMapping("api/attendance-corrections")
public class AttendanceCorrectionController {

    private final AttendanceCorrectionService correctionService;

    public AttendanceCorrectionController(AttendanceCorrectionService correctionService) {
        this.correctionService = correctionService;
    }

    @Operation(summary = "Ask for an attendance record to be corrected")
    @PostMapping
    public CorrectionResponse request(@Valid @RequestBody CorrectionRequest request) {
        return correctionService.request(request);
    }

    @Operation(summary = "Correction requests the caller may see")
    @GetMapping
    public PageResponse<CorrectionResponse> getAll(
            @RequestParam(required = false) CorrectionStatus status,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return correctionService.getAll(status, page, size);
    }

    @Operation(summary = "One correction request")
    @GetMapping("/{id}")
    public CorrectionResponse getById(@PathVariable Long id) {
        return correctionService.getById(id);
    }

    @Operation(summary = "Approve and apply a correction")
    @PatchMapping("/{id}/approve")
    public CorrectionResponse approve(@PathVariable Long id, @Valid @RequestBody CorrectionDecisionRequest request) {
        return correctionService.approve(id, request);
    }

    @Operation(summary = "Reject a correction")
    @PatchMapping("/{id}/reject")
    public CorrectionResponse reject(@PathVariable Long id, @Valid @RequestBody CorrectionDecisionRequest request) {
        return correctionService.reject(id, request);
    }

    @Operation(summary = "Withdraw your own request")
    @PatchMapping("/{id}/cancel")
    public CorrectionResponse cancel(@PathVariable Long id) {
        return correctionService.cancel(id);
    }
}
