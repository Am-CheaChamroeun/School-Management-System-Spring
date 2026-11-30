package school_management_system.com.school_management_system.notification;

import jakarta.validation.constraints.NotNull;

public record PreferenceItem(
        @NotNull(message = "category is required") NotificationCategory category,
        @NotNull(message = "inApp is required") Boolean inApp,
        @NotNull(message = "email is required") Boolean email) {
}
