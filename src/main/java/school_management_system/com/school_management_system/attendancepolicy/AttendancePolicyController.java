package school_management_system.com.school_management_system.attendancepolicy;

import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("api/attendance-policy")
public class AttendancePolicyController {

    private final AttendancePolicyService attendancePolicyService;

    public AttendancePolicyController(AttendancePolicyService attendancePolicyService) {
        this.attendancePolicyService = attendancePolicyService;
    }

    @Operation(summary = "Alert thresholds and correction rules")
    @GetMapping
    public AttendancePolicyResponse get() {
        return attendancePolicyService.get();
    }

    @Operation(summary = "Replace the attendance rules")
    @PutMapping
    public AttendancePolicyResponse update(@Valid @RequestBody AttendancePolicyRequest request) {
        return attendancePolicyService.update(request);
    }
}
