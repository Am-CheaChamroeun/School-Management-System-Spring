package school_management_system.com.school_management_system.assignment;

import java.util.List;

import io.swagger.v3.oas.annotations.Operation;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import school_management_system.com.school_management_system.common.response.PageResponse;

@RestController
@RequestMapping("api")
public class AssignmentProgressController {

    private final AssignmentProgressService progressService;

    public AssignmentProgressController(AssignmentProgressService progressService) {
        this.progressService = progressService;
    }

    @Operation(summary = "A student's assignments with where each one stands")
    @GetMapping("/students/{studentId}/assignments")
    public PageResponse<StudentAssignmentResponse> getForStudent(
            @PathVariable Long studentId,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return progressService.getForStudent(studentId, page, size);
    }

    @Operation(summary = "Enrolled students who have not handed in (unpaged)")
    @GetMapping("/assignments/{assignmentId}/missing")
    public List<MissingSubmissionResponse> getMissing(@PathVariable Long assignmentId) {
        return progressService.getMissing(assignmentId);
    }
}
