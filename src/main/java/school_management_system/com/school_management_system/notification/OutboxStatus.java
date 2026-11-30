package school_management_system.com.school_management_system.notification;

public enum OutboxStatus {
    PENDING,
    // Claimed by a sender. If it never reports back, the row becomes due again.
    SENDING,
    SENT,
    FAILED
}
