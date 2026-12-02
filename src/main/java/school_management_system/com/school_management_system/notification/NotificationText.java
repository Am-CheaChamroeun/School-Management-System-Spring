package school_management_system.com.school_management_system.notification;

/** Small helpers for composing notification messages. */
public final class NotificationText {

    private NotificationText() {
    }

    /** " Reason: ..." shortened to fit, or nothing when there is no reason. */
    public static String reason(String reason, int maxLength) {
        if (reason == null || reason.isBlank()) {
            return "";
        }
        String text = reason.trim();
        return " Reason: " + (text.length() <= maxLength ? text : text.substring(0, maxLength - 3) + "...");
    }
}
