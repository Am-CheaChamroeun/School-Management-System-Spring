package school_management_system.com.school_management_system.assignment;

import org.springframework.web.bind.annotation.PatchMapping;
import io.swagger.v3.oas.annotations.Operation;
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
@RequestMapping("api/assignments")
public class AssignmentController {

    private final AssignmentService assignmentService;

    private final GradebookService gradebookService;

    public AssignmentController(AssignmentService assignmentService, GradebookService gradebookService) {
        this.assignmentService = assignmentService;
        this.gradebookService = gradebookService;
    }

    @Operation(summary = "Create assignment")
    @PostMapping
    public AssignmentResponse create(@Valid @RequestBody AssignmentRequest request) {
        return assignmentService.create(request);
    }

    @Operation(summary = "View an assignment the caller is allowed to see")
    @GetMapping("/{id}")
    public AssignmentResponse getById(@PathVariable Long id) {
        return assignmentService.getById(id);
    }

    @Operation(summary = "List; students by active enrollment, teachers by subject")
    @GetMapping
    public PageResponse<AssignmentResponse> getAll(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return assignmentService.getAll(page, size);
    }

    @Operation(summary = "Replace assignment")
    @PutMapping("/{id}")
    public AssignmentResponse update(@PathVariable Long id, @Valid @RequestBody AssignmentRequest request) {
        return assignmentService.update(id, request);
    }

    @Operation(summary = "Send marked submissions to the gradebook as draft grades")
    @PostMapping("/{id}/gradebook")
    public GradebookResponse sendToGradebook(@PathVariable Long id,
            @RequestBody(required = false) GradebookRequest request) {
        return gradebookService.send(id, request);
    }

    @Operation(summary = "Publish a draft")
    @PatchMapping("/{id}/publish")
    public AssignmentResponse publish(@PathVariable Long id) {
        return assignmentService.publish(id);
    }

    @Operation(summary = "Delete assignment (hard delete)")
    @DeleteMapping("/{id}")
    public void delete(@PathVariable Long id) {
        assignmentService.delete(id);
    }
}
