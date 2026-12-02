package school_management_system.com.school_management_system.rollover;

import io.swagger.v3.oas.annotations.Operation;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;

@RestController
@RequestMapping("api/rollover")
public class RolloverController {

    private final RolloverService rolloverService;

    public RolloverController(RolloverService rolloverService) {
        this.rolloverService = rolloverService;
    }

    @Operation(summary = "Show promotion, graduation and capacity effects")
    @PostMapping("/preview")
    public RolloverResponse preview(@Valid @RequestBody RolloverRequest request) {
        return rolloverService.preview(request);
    }

    @Operation(summary = "Apply the plan once per cycle in one transaction; rejects capacity problems")
    @PostMapping("/execute")
    public RolloverResponse execute(@Valid @RequestBody RolloverRequest request) {
        return rolloverService.execute(request);
    }
}
