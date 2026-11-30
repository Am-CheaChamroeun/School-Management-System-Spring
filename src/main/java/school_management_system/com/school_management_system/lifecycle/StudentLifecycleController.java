package school_management_system.com.school_management_system.lifecycle;

import java.util.List;

import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("api")
public class StudentLifecycleController {

    private final StudentLifecycleService lifecycleService;

    public StudentLifecycleController(StudentLifecycleService lifecycleService) {
        this.lifecycleService = lifecycleService;
    }

    @Operation(summary = "Withdraw a student: leaves the class, drops active enrollments, disables sign-in")
    @PostMapping("/students/{id}/withdraw")
    public StudentHistoryResponse withdraw(@PathVariable Long id, @Valid @RequestBody WithdrawRequest request) {
        return lifecycleService.withdraw(id, request);
    }

    @Operation(summary = "Bring a withdrawn student back and restore sign-in")
    @PostMapping("/students/{id}/reactivate")
    public StudentHistoryResponse reactivate(@PathVariable Long id, @Valid @RequestBody ReactivateRequest request) {
        return lifecycleService.reactivate(id, request);
    }

    @Operation(summary = "Move a student to another classroom and record why")
    @PostMapping("/students/{id}/transfer")
    public StudentHistoryResponse transfer(@PathVariable Long id, @Valid @RequestBody TransferRequest request) {
        return lifecycleService.transfer(id, request);
    }

    @Operation(summary = "Status, classroom and enrollment history of a student")
    @GetMapping("/students/{id}/history")
    public StudentHistoryResponse getHistory(@PathVariable Long id) {
        return lifecycleService.getHistory(id);
    }

    @Operation(summary = "Who has been homeroom teacher of a classroom")
    @GetMapping("/classrooms/{id}/homeroom-history")
    public List<HomeroomHistoryEntry> getHomeroomHistory(@PathVariable Long id) {
        return lifecycleService.getHomeroomHistory(id);
    }
}
