package school_management_system.com.school_management_system.term;

import io.swagger.v3.oas.annotations.Operation;
import java.util.List;

import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;

@RestController
@RequestMapping("api/terms")
public class TermController {

    private final TermService termService;

    public TermController(TermService termService) {
        this.termService = termService;
    }

    @Operation(summary = "Create term")
    @PostMapping
    public TermResponse create(@Valid @RequestBody TermRequest request) {
        return termService.create(request);
    }

    @Operation(summary = "Current term")
    @GetMapping("/current")
    public TermResponse getCurrent() {
        return termService.getCurrent();
    }

    @Operation(summary = "View one term")
    @GetMapping("/{id}")
    public TermResponse getById(@PathVariable Long id) {
        return termService.getById(id);
    }

    @Operation(summary = "List terms (unpaged)")
    @GetMapping
    public List<TermResponse> getAll() {
        return termService.getAll();
    }

    @Operation(summary = "Replace term")
    @PutMapping("/{id}")
    public TermResponse update(@PathVariable Long id, @Valid @RequestBody TermRequest request) {
        return termService.update(id, request);
    }

    @Operation(summary = "Delete term (hard delete)")
    @DeleteMapping("/{id}")
    public void delete(@PathVariable Long id) {
        termService.delete(id);
    }

    @Operation(summary = "Make this the only current term")
    @PatchMapping("/{id}/activate")
    public TermResponse activate(@PathVariable Long id) {
        return termService.activate(id);
    }

    @Operation(summary = "Open self-enrollment")
    @PatchMapping("/{id}/open-registration")
    public TermResponse openRegistration(@PathVariable Long id) {
        return termService.openRegistration(id);
    }

    @Operation(summary = "Close self-enrollment")
    @PatchMapping("/{id}/close-registration")
    public TermResponse closeRegistration(@PathVariable Long id) {
        return termService.closeRegistration(id);
    }
}
