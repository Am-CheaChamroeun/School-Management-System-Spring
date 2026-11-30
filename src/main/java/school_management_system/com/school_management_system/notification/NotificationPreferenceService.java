package school_management_system.com.school_management_system.notification;

import java.util.List;

public interface NotificationPreferenceService {

    /** Every category, with the caller's choice or the default. */
    List<PreferenceItem> getOwn();

    /** Saves the categories listed; others keep their current choice. */
    List<PreferenceItem> updateOwn(PreferencesRequest request);
}
