package school_management_system.com.school_management_system.timetable;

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
@RequestMapping("api/timetables")
public class TimetableController {

    private final TimetableService timetableService;

    public TimetableController(TimetableService timetableService) {
        this.timetableService = timetableService;
    }

    @PostMapping
    public TimetableResponse create(@Valid @RequestBody TimetableRequest request) {
        return timetableService.create(request);
    }

    @GetMapping("/{id}")
    public TimetableResponse getById(@PathVariable Long id) {
        return timetableService.getById(id);
    }

    @GetMapping
    public PageResponse<TimetableResponse> getAll(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return timetableService.getAll(page, size);
    }

    @PutMapping("/{id}")
    public TimetableResponse update(@PathVariable Long id, @Valid @RequestBody TimetableRequest request) {
        return timetableService.update(id, request);
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable Long id) {
        timetableService.delete(id);
    }
}
