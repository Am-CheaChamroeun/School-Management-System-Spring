package school_management_system.com.school_management_system.rollover;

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

    @PostMapping("/preview")
    public RolloverResponse preview(@Valid @RequestBody RolloverRequest request) {
        return rolloverService.preview(request);
    }

    @PostMapping("/execute")
    public RolloverResponse execute(@Valid @RequestBody RolloverRequest request) {
        return rolloverService.execute(request);
    }
}
