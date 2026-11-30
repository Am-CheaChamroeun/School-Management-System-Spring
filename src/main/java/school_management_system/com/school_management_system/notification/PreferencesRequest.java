package school_management_system.com.school_management_system.notification;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

public record PreferencesRequest(
        @NotEmpty(message = "preferences are required") List<@NotNull @Valid PreferenceItem> preferences) {
}
