package school_management_system.com.school_management_system.checkin;

import io.swagger.v3.oas.annotations.Operation;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jakarta.servlet.http.HttpServletRequest;
import school_management_system.com.school_management_system.common.response.PageResponse;

@RestController
@RequestMapping("api/check-ins")
public class CheckInController {

    private final CheckInService checkInService;

    public CheckInController(CheckInService checkInService) {
        this.checkInService = checkInService;
    }

    @Operation(summary = "Open on-site session; allowed networks only")
    @PostMapping("/check-in")
    public CheckInResponse checkIn(HttpServletRequest request) {
        return checkInService.checkIn(request.getRemoteAddr());
    }

    @Operation(summary = "Close open session; allowed networks only")
    @PostMapping("/check-out")
    public CheckInResponse checkOut(HttpServletRequest request) {
        return checkInService.checkOut(request.getRemoteAddr());
    }

    @Operation(summary = "Own sessions")
    @GetMapping("/me")
    public PageResponse<CheckInResponse> getMine(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return checkInService.getMine(page, size);
    }

    @Operation(summary = "All sessions")
    @GetMapping
    public PageResponse<CheckInResponse> getAll(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return checkInService.getAll(page, size);
    }
}
