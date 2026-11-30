package school_management_system.com.school_management_system.teacher;

import io.swagger.v3.oas.annotations.Operation;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import school_management_system.com.school_management_system.common.response.PageResponse;

@RestController
@RequestMapping("api/teachers")
public class TeacherController {

    private final TeacherService teacherService;

    public TeacherController(TeacherService teacherService) {
        this.teacherService = teacherService;
    }

    @Operation(summary = "Create teacher")
    @PostMapping
    public TeacherResponse create(@Valid @RequestBody TeacherRequest request) {
        return teacherService.create(request);
    }

    @Operation(summary = "Teacher dashboard")
    @GetMapping("/me")
    public TeacherMeResponse getMe() {
        return teacherService.getMe();
    }

    @Operation(summary = "Update own phone number")
    @PatchMapping("/me")
    public TeacherResponse updateOwnPhoneNumber(@Valid @RequestBody UpdateOwnPhoneNumberRequest request) {
        return teacherService.updateOwnPhoneNumber(request);
    }

    @Operation(summary = "View one teacher")
    @GetMapping("/{id}")
    public TeacherResponse getById(@PathVariable Long id) {
        return teacherService.getById(id);
    }

    @Operation(summary = "List teachers")
    @GetMapping
    public PageResponse<TeacherResponse> getAll(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return teacherService.getAll(page, size);
    }

    @Operation(summary = "Replace teacher")
    @PutMapping("/{id}")
    public TeacherResponse update(@PathVariable Long id, @Valid @RequestBody TeacherRequest request) {
        return teacherService.update(id, request);
    }

    @Operation(summary = "Delete teacher (hard delete)")
    @DeleteMapping("/{id}")
    public void delete(@PathVariable Long id) {
        teacherService.delete(id);
    }

    @Operation(summary = "Replace subject assignments")
    @PutMapping("/{id}/subjects")
    public TeacherResponse assignSubjects(@PathVariable Long id, @Valid @RequestBody AssignSubjectsRequest request) {
        return teacherService.assignSubjects(id, request.getSubjectIds());
    }
}
