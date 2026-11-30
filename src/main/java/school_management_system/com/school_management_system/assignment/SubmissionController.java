package school_management_system.com.school_management_system.assignment;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;

@RestController
@RequestMapping("api/assignments/{assignmentId}/submissions")
public class SubmissionController {

    private final SubmissionService submissionService;

    public SubmissionController(SubmissionService submissionService) {
        this.submissionService = submissionService;
    }

    @PostMapping
    public SubmissionResponse submit(@PathVariable Long assignmentId, @Valid @RequestBody SubmissionRequest request) {
        return submissionService.submit(assignmentId, request);
    }

    @GetMapping
    public List<SubmissionResponse> getAll(@PathVariable Long assignmentId) {
        return submissionService.getForAssignment(assignmentId);
    }
}
