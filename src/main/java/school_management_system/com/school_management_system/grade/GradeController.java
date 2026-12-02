package school_management_system.com.school_management_system.grade;

import io.swagger.v3.oas.annotations.Operation;
import java.util.List;

import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import school_management_system.com.school_management_system.common.response.PageResponse;

@RestController
@RequestMapping("api/grades")
public class GradeController {

    private final GradeService gradeService;

    public GradeController(GradeService gradeService) {
        this.gradeService = gradeService;
    }

    @Operation(summary = "Enter score 0-100; assigned class only; one per exam type and date; draft hides it until published")
    @PostMapping
    public GradeResponse create(@Valid @RequestBody GradeRequest request) {
        return gradeService.create(request);
    }

    @Operation(summary = "Bulk entry for one subject, exam type and date; all or nothing")
    @PostMapping("/bulk")
    public List<GradeResponse> createBulk(@Valid @RequestBody BulkGradeRequest request) {
        return gradeService.createBulk(request);
    }

    @Operation(summary = "View; unpublished grades do not exist for students and parents")
    @GetMapping("/{id}")
    public GradeResponse getById(@PathVariable Long id) {
        return gradeService.getById(id);
    }

    @Operation(summary = "List, optional status filter; families receive published grades only")
    @GetMapping
    public PageResponse<GradeResponse> getAll(
            @RequestParam(required = false) GradeStatus status,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return gradeService.getAll(status, page, size);
    }

    @Operation(summary = "Update; a published grade needs reason; locked grades are refused")
    @PutMapping("/{id}")
    public GradeResponse update(@PathVariable Long id, @Valid @RequestBody GradeRequest request) {
        return gradeService.update(id, request);
    }

    @Operation(summary = "Delete an unpublished grade; history is kept")
    @DeleteMapping("/{id}")
    public void delete(@PathVariable Long id) {
        gradeService.delete(id);
    }

    @Operation(summary = "Send draft grades for review")
    @PostMapping("/submit")
    public List<GradeResponse> submit(@Valid @RequestBody GradeIdsRequest request) {
        return gradeService.submit(request);
    }

    @Operation(summary = "Make draft or submitted grades visible to students and parents")
    @PostMapping("/publish")
    public List<GradeResponse> publish(@Valid @RequestBody GradeIdsRequest request) {
        return gradeService.publish(request);
    }

    @Operation(summary = "Return submitted or published grades to draft, with a reason")
    @PostMapping("/return")
    public List<GradeResponse> returnForCorrection(@Valid @RequestBody GradeIdsRequest request) {
        return gradeService.returnForCorrection(request);
    }

    @Operation(summary = "Make published grades final")
    @PostMapping("/lock")
    public List<GradeResponse> lock(@Valid @RequestBody GradeIdsRequest request) {
        return gradeService.lock(request);
    }

    @Operation(summary = "Reopen locked grades, with a reason")
    @PostMapping("/unlock")
    public List<GradeResponse> unlock(@Valid @RequestBody GradeIdsRequest request) {
        return gradeService.unlock(request);
    }

    @Operation(summary = "Every change made to a grade")
    @GetMapping("/{id}/history")
    public List<GradeHistoryResponse> getHistory(@PathVariable Long id) {
        return gradeService.getHistory(id);
    }
}
