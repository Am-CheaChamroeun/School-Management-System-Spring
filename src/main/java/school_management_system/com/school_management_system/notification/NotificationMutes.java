package school_management_system.com.school_management_system.notification;

import org.springframework.stereotype.Component;

import school_management_system.com.school_management_system.user.User;

/** Whether a person has switched a channel off. Everything is on until they do. */
@Component
public class NotificationMutes {

    private final NotificationPreferenceRepository repository;

    public NotificationMutes(NotificationPreferenceRepository repository) {
        this.repository = repository;
    }

    public boolean isInAppMuted(Long userId, NotificationCategory category) {
        return repository.findByUserIdAndCategory(userId, category)
                .map(preference -> !preference.isInApp())
                .orElse(false);
    }

    /** A person without an account has no preferences, so nothing is muted. */
    public boolean isEmailMuted(User user, NotificationCategory category) {
        return user != null && isEmailMuted(user.getId(), category);
    }

    public boolean isEmailMuted(Long userId, NotificationCategory category) {
        return userId != null && repository.findByUserIdAndCategory(userId, category)
                .map(preference -> !preference.isEmail())
                .orElse(false);
    }
}
