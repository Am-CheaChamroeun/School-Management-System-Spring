package school_management_system.com.school_management_system.timetable;

import org.springframework.web.bind.annotation.PatchMapping;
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
@RequestMapping("api/timetables")
public class TimetableController {

    private final TimetableService timetableService;

    public TimetableController(TimetableService timetableService) {
        this.timetableService = timetableService;
    }

    @Operation(summary = "Create slot; teacher qualified; no teacher, classroom or room overlap")
    @PostMapping
    public TimetableResponse create(@Valid @RequestBody TimetableRequest request) {
        return timetableService.create(request);
    }

    @Operation(summary = "View one timetable slot")
    @GetMapping("/{id}")
    public TimetableResponse getById(@PathVariable Long id) {
        return timetableService.getById(id);
    }

    @Operation(summary = "List timetable slots")
    @GetMapping
    public PageResponse<TimetableResponse> getAll(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return timetableService.getAll(page, size);
    }

    @Operation(summary = "Weekly slots for a teacher")
    @GetMapping("/teacher/{teacherId}")
    public List<TimetableResponse> getByTeacherId(@PathVariable Long teacherId,
            @RequestParam(defaultValue = "false") boolean includeEnded) {
        return timetableService.getByTeacherId(teacherId, includeEnded);
    }

    @Operation(summary = "Weekly slots for a classroom")
    @GetMapping("/classroom/{classRoomId}")
    public List<TimetableResponse> getByClassRoomId(@PathVariable Long classRoomId,
            @RequestParam(defaultValue = "false") boolean includeEnded) {
        return timetableService.getByClassRoomId(classRoomId, includeEnded);
    }

    @Operation(summary = "Replace timetable slot")
    @PutMapping("/{id}")
    public TimetableResponse update(@PathVariable Long id, @Valid @RequestBody TimetableRequest request) {
        return timetableService.update(id, request);
    }

    @Operation(summary = "End a weekly slot on a date, keeping it as history")
    @PatchMapping("/{id}/end")
    public TimetableResponse end(@PathVariable Long id, @Valid @RequestBody EndTimetableRequest request) {
        return timetableService.end(id, request);
    }

    @Operation(summary = "Delete timetable slot (hard delete)")
    @DeleteMapping("/{id}")
    public void delete(@PathVariable Long id) {
        timetableService.delete(id);
    }
}
