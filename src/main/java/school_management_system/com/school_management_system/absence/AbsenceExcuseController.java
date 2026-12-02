package school_management_system.com.school_management_system.absence;

import io.swagger.v3.oas.annotations.Operation;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import school_management_system.com.school_management_system.common.response.PageResponse;

@RestController
@RequestMapping("api/absence-excuses")
public class AbsenceExcuseController {

    private final AbsenceExcuseService absenceExcuseService;

    public AbsenceExcuseController(AbsenceExcuseService absenceExcuseService) {
        this.absenceExcuseService = absenceExcuseService;
    }

    @Operation(summary = "Excuse a linked child, dates up to today")
    @PostMapping
    public AbsenceExcuseResponse create(@Valid @RequestBody AbsenceExcuseRequest request) {
        return absenceExcuseService.create(request);
    }

    @Operation(summary = "Own excuses")
    @GetMapping("/me")
    public PageResponse<AbsenceExcuseResponse> getMine(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return absenceExcuseService.getMine(page, size);
    }

    @Operation(summary = "Review queue; teachers see homeroom students")
    @GetMapping
    public PageResponse<AbsenceExcuseResponse> getAll(
            @RequestParam(required = false) AbsenceExcuseStatus status,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return absenceExcuseService.getAll(status, page, size);
    }

    @Operation(summary = "Approve; ABSENT rows in range become EXCUSED")
    @PatchMapping("/{id}/approve")
    public AbsenceExcuseResponse approve(
            @PathVariable Long id, @Valid @RequestBody(required = false) AbsenceExcuseDecisionRequest request) {
        return absenceExcuseService.approve(id, request != null ? request : new AbsenceExcuseDecisionRequest());
    }

    @Operation(summary = "Reject")
    @PatchMapping("/{id}/reject")
    public AbsenceExcuseResponse reject(
            @PathVariable Long id, @Valid @RequestBody(required = false) AbsenceExcuseDecisionRequest request) {
        return absenceExcuseService.reject(id, request != null ? request : new AbsenceExcuseDecisionRequest());
    }
}
