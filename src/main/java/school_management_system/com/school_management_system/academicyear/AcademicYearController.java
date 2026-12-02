package school_management_system.com.school_management_system.academicyear;

import java.util.List;

import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("api/academic-years")
public class AcademicYearController {

    private final AcademicYearService academicYearService;

    public AcademicYearController(AcademicYearService academicYearService) {
        this.academicYearService = academicYearService;
    }

    @Operation(summary = "Create an academic year")
    @PostMapping
    public AcademicYearResponse create(@Valid @RequestBody AcademicYearRequest request) {
        return academicYearService.create(request);
    }

    @Operation(summary = "List academic years with their terms")
    @GetMapping
    public List<AcademicYearResponse> getAll() {
        return academicYearService.getAll();
    }

    @Operation(summary = "View one academic year")
    @GetMapping("/{id}")
    public AcademicYearResponse getById(@PathVariable Long id) {
        return academicYearService.getById(id);
    }

    @Operation(summary = "Rename or re-date a year that is not closed")
    @PutMapping("/{id}")
    public AcademicYearResponse update(@PathVariable Long id, @Valid @RequestBody AcademicYearRequest request) {
        return academicYearService.update(id, request);
    }

    @Operation(summary = "Delete a planned year that has no terms")
    @DeleteMapping("/{id}")
    public void delete(@PathVariable Long id) {
        academicYearService.delete(id);
    }

    @Operation(summary = "Put a term into the year; its dates must fit inside it")
    @PutMapping("/{id}/terms/{termId}")
    public AcademicYearResponse addTerm(@PathVariable Long id, @PathVariable Long termId) {
        return academicYearService.addTerm(id, termId);
    }

    @Operation(summary = "Make this the active year; only one year is active")
    @PatchMapping("/{id}/activate")
    public AcademicYearResponse activate(@PathVariable Long id) {
        return academicYearService.activate(id);
    }

    @Operation(summary = "Preview closing: blockers and affected enrollments")
    @GetMapping("/{id}/closure-check")
    public ClosureCheckResponse checkClosure(@PathVariable Long id) {
        return academicYearService.checkClosure(id);
    }

    @Operation(summary = "Close the year; its records become read-only. Cannot be undone")
    @PatchMapping("/{id}/close")
    public AcademicYearResponse close(@PathVariable Long id) {
        return academicYearService.close(id);
    }
}
