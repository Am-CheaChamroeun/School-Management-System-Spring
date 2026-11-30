package school_management_system.com.school_management_system.term;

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

    @PostMapping
    public TermResponse create(@Valid @RequestBody TermRequest request) {
        return termService.create(request);
    }

    @GetMapping("/current")
    public TermResponse getCurrent() {
        return termService.getCurrent();
    }

    @GetMapping("/{id}")
    public TermResponse getById(@PathVariable Long id) {
        return termService.getById(id);
    }

    @GetMapping
    public List<TermResponse> getAll() {
        return termService.getAll();
    }

    @PutMapping("/{id}")
    public TermResponse update(@PathVariable Long id, @Valid @RequestBody TermRequest request) {
        return termService.update(id, request);
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable Long id) {
        termService.delete(id);
    }

    @PatchMapping("/{id}/activate")
    public TermResponse activate(@PathVariable Long id) {
        return termService.activate(id);
    }

    @PatchMapping("/{id}/open-registration")
    public TermResponse openRegistration(@PathVariable Long id) {
        return termService.openRegistration(id);
    }

    @PatchMapping("/{id}/close-registration")
    public TermResponse closeRegistration(@PathVariable Long id) {
        return termService.closeRegistration(id);
    }
}
