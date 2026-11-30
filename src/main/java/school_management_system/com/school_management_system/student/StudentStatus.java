package school_management_system.com.school_management_system.student;

public enum StudentStatus {
    ACTIVE,
    // Set by the year-end rollover; the student keeps their records but no classroom.
    GRADUATED,
    // Left the school; records are kept and the student can be reactivated.
    WITHDRAWN
}
