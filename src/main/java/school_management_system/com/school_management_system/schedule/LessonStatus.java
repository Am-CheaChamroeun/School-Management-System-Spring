package school_management_system.com.school_management_system.schedule;

public enum LessonStatus {
    SCHEDULED,
    CANCELLED,
    RESCHEDULED,
    SUBSTITUTED,
    /** The class is sitting an exam at that time, so the lesson is not held. */
    REPLACED_BY_EXAM
}
