package school_management_system.com.school_management_system.notification;

import java.util.List;

import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("api/notification-preferences")
public class NotificationPreferenceController {

    private final NotificationPreferenceService preferenceService;

    public NotificationPreferenceController(NotificationPreferenceService preferenceService) {
        this.preferenceService = preferenceService;
    }

    @Operation(summary = "Which notifications you receive")
    @GetMapping
    public List<PreferenceItem> getOwn() {
        return preferenceService.getOwn();
    }

    @Operation(summary = "Change which notifications you receive")
    @PutMapping
    public List<PreferenceItem> updateOwn(@Valid @RequestBody PreferencesRequest request) {
        return preferenceService.updateOwn(request);
    }
}
