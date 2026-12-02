package school_management_system.com.school_management_system.guardian;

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
@RequestMapping("api/guardians")
public class GuardianController {

    private final GuardianService guardianService;

    public GuardianController(GuardianService guardianService) {
        this.guardianService = guardianService;
    }

    @Operation(summary = "Create guardian")
    @PostMapping
    public GuardianResponse create(@Valid @RequestBody GuardianRequest request) {
        return guardianService.create(request);
    }

    @Operation(summary = "View one guardian")
    @GetMapping("/{id}")
    public GuardianResponse getById(@PathVariable Long id) {
        return guardianService.getById(id);
    }

    @Operation(summary = "List guardians")
    @GetMapping
    public PageResponse<GuardianResponse> getAll(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return guardianService.getAll(page, size);
    }

    @Operation(summary = "Replace guardian")
    @PutMapping("/{id}")
    public GuardianResponse update(@PathVariable Long id, @Valid @RequestBody GuardianRequest request) {
        return guardianService.update(id, request);
    }

    @Operation(summary = "Delete guardian (hard delete)")
    @DeleteMapping("/{id}")
    public void delete(@PathVariable Long id) {
        guardianService.delete(id);
    }

    @Operation(summary = "Replace linked students")
    @PutMapping("/{id}/students")
    public GuardianResponse assignStudents(@PathVariable Long id, @Valid @RequestBody AssignStudentsRequest request) {
        return guardianService.assignStudents(id, request.getStudentIds());
    }
}
