package school_management_system.com.school_management_system.classroom;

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
@RequestMapping("api/classrooms")
public class ClassRoomController {

    private final ClassRoomService classRoomService;

    public ClassRoomController(ClassRoomService classRoomService) {
        this.classRoomService = classRoomService;
    }

    @Operation(summary = "Create classroom")
    @PostMapping
    public ClassRoomResponse create(@Valid @RequestBody ClassRoomRequest request) {
        return classRoomService.create(request);
    }

    @Operation(summary = "View one classroom")
    @GetMapping("/{id}")
    public ClassRoomResponse getById(@PathVariable Long id) {
        return classRoomService.getById(id);
    }

    @Operation(summary = "List classrooms")
    @GetMapping
    public PageResponse<ClassRoomResponse> getAll(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return classRoomService.getAll(page, size);
    }

    @Operation(summary = "Replace classroom")
    @PutMapping("/{id}")
    public ClassRoomResponse update(@PathVariable Long id, @Valid @RequestBody ClassRoomRequest request) {
        return classRoomService.update(id, request);
    }

    @Operation(summary = "Delete classroom (hard delete)")
    @DeleteMapping("/{id}")
    public void delete(@PathVariable Long id) {
        classRoomService.delete(id);
    }
}
