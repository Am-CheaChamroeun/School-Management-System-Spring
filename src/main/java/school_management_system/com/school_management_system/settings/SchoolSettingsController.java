package school_management_system.com.school_management_system.settings;

import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("api/school-settings")
public class SchoolSettingsController {

    private final SchoolSettingsService settingsService;

    public SchoolSettingsController(SchoolSettingsService settingsService) {
        this.settingsService = settingsService;
    }

    @Operation(summary = "The school's name, contact details and currency")
    @GetMapping
    public SchoolSettingsResponse get() {
        return settingsService.get();
    }

    @Operation(summary = "Replace the school settings")
    @PutMapping
    public SchoolSettingsResponse update(@Valid @RequestBody SchoolSettingsRequest request) {
        return settingsService.update(request);
    }
}
