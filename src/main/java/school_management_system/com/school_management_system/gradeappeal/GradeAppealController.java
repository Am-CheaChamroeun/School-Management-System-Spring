package school_management_system.com.school_management_system.gradeappeal;

import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import school_management_system.com.school_management_system.common.response.PageResponse;

@RestController
@RequestMapping("api/grade-appeals")
public class GradeAppealController {

    private final GradeAppealService appealService;

    public GradeAppealController(GradeAppealService appealService) {
        this.appealService = appealService;
    }

    @Operation(summary = "Appeal one of your own published grades")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public GradeAppealResponse create(@Valid @RequestBody GradeAppealRequest request) {
        return appealService.create(request);
    }

    @Operation(summary = "List the appeals the caller may see")
    @GetMapping
    public PageResponse<GradeAppealResponse> getAll(
            @RequestParam(required = false) GradeAppealStatus status,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return appealService.getAll(status, page, size);
    }

    @Operation(summary = "Agree the grade needs correcting (does not change it)")
    @PatchMapping("/{id}/accept")
    public GradeAppealResponse accept(@PathVariable Long id,
            @Valid @RequestBody GradeAppealDecisionRequest request) {
        return appealService.accept(id, request);
    }

    @Operation(summary = "Refuse an appeal, saying why")
    @PatchMapping("/{id}/reject")
    public GradeAppealResponse reject(@PathVariable Long id,
            @Valid @RequestBody GradeAppealDecisionRequest request) {
        return appealService.reject(id, request);
    }

    @Operation(summary = "Withdraw your own pending appeal")
    @PatchMapping("/{id}/withdraw")
    public GradeAppealResponse withdraw(@PathVariable Long id) {
        return appealService.withdraw(id);
    }
}
