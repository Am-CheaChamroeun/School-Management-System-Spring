package school_management_system.com.school_management_system.assignment;

import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import school_management_system.com.school_management_system.common.response.PageResponse;

@RestController
@RequestMapping("api")
public class SubmissionReviewController {

    private final SubmissionReviewService reviewService;

    public SubmissionReviewController(SubmissionReviewService reviewService) {
        this.reviewService = reviewService;
    }

    @Operation(summary = "Your own submission for an assignment")
    @GetMapping("/assignments/{assignmentId}/submissions/mine")
    public SubmissionDetailResponse getOwn(@PathVariable Long assignmentId) {
        return reviewService.getOwn(assignmentId);
    }

    @Operation(summary = "One submission with earlier attempts and files")
    @GetMapping("/assignments/{assignmentId}/submissions/{submissionId}")
    public SubmissionDetailResponse get(@PathVariable Long assignmentId, @PathVariable Long submissionId) {
        return reviewService.get(assignmentId, submissionId);
    }

    @Operation(summary = "A student's submissions, newest first")
    @GetMapping("/students/{studentId}/submissions")
    public PageResponse<SubmissionResponse> getForStudent(
            @PathVariable Long studentId,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return reviewService.getForStudent(studentId, page, size);
    }

    @Operation(summary = "Give feedback and a score")
    @PutMapping("/assignments/{assignmentId}/submissions/{submissionId}/review")
    public SubmissionResponse review(@PathVariable Long assignmentId, @PathVariable Long submissionId,
            @Valid @RequestBody ReviewRequest request) {
        return reviewService.review(assignmentId, submissionId, request);
    }

    @Operation(summary = "Ask for another attempt")
    @PatchMapping("/assignments/{assignmentId}/submissions/{submissionId}/return")
    public SubmissionResponse returnForResubmission(@PathVariable Long assignmentId,
            @PathVariable Long submissionId, @Valid @RequestBody ReturnRequest request) {
        return reviewService.returnForResubmission(assignmentId, submissionId, request);
    }
}
