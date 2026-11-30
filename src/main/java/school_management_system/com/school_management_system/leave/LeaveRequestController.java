package school_management_system.com.school_management_system.leave;

import io.swagger.v3.oas.annotations.Operation;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import school_management_system.com.school_management_system.common.response.PageResponse;

@RestController
@RequestMapping("api/leave-requests")
public class LeaveRequestController {

    private final LeaveRequestService leaveRequestService;

    public LeaveRequestController(LeaveRequestService leaveRequestService) {
        this.leaveRequestService = leaveRequestService;
    }

    @Operation(summary = "Request leave; start today or later")
    @PostMapping
    public LeaveRequestResponse create(@Valid @RequestBody LeaveRequestRequest request) {
        return leaveRequestService.create(request);
    }

    @Operation(summary = "Own requests")
    @GetMapping("/me")
    public PageResponse<LeaveRequestResponse> getMine(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return leaveRequestService.getMine(page, size);
    }

    @Operation(summary = "Review queue; teachers see homeroom students")
    @GetMapping
    public PageResponse<LeaveRequestResponse> getAll(
            @RequestParam(required = false) LeaveRequestStatus status,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return leaveRequestService.getAll(status, page, size);
    }

    @Operation(summary = "Cancel own pending request")
    @PatchMapping("/{id}/cancel")
    public void cancel(@PathVariable Long id) {
        leaveRequestService.cancel(id);
    }

    @Operation(summary = "Approve; teacher must be homeroom teacher")
    @PatchMapping("/{id}/approve")
    public LeaveRequestResponse approve(
            @PathVariable Long id, @Valid @RequestBody(required = false) LeaveRequestDecisionRequest request) {
        return leaveRequestService.approve(id, request != null ? request : new LeaveRequestDecisionRequest());
    }

    @Operation(summary = "Reject; teacher must be homeroom teacher")
    @PatchMapping("/{id}/reject")
    public LeaveRequestResponse reject(
            @PathVariable Long id, @Valid @RequestBody(required = false) LeaveRequestDecisionRequest request) {
        return leaveRequestService.reject(id, request != null ? request : new LeaveRequestDecisionRequest());
    }
}
