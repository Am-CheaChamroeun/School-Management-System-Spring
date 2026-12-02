package school_management_system.com.school_management_system.notification;

public enum NotificationCategory {
    ACADEMIC,
    ATTENDANCE,
    FINANCE,
    ANNOUNCEMENT,
    MESSAGE,
    GENERAL;

    public static NotificationCategory of(NotificationType type) {
        return switch (type) {
            case GRADE_POSTED, ASSIGNMENT_PUBLISHED, SUBMISSION_REVIEWED, LESSON_CHANGED,
                    STUDENT_PROMOTED, STUDENT_GRADUATED,
                    GRADE_RETURNED, GRADE_APPEAL_DECIDED -> ACADEMIC;
            case ABSENCE_RECORDED, ATTENDANCE_THRESHOLD, ATTENDANCE_CORRECTION, ABSENCE_EXCUSE_SUBMITTED,
                    ABSENCE_EXCUSE_APPROVED, ABSENCE_EXCUSE_REJECTED -> ATTENDANCE;
            case INVOICE_OVERDUE, PAYMENT_REMINDER -> FINANCE;
            case ANNOUNCEMENT_POSTED -> ANNOUNCEMENT;
            case NEW_MESSAGE -> MESSAGE;
            case LEAVE_REQUEST_APPROVED, LEAVE_REQUEST_REJECTED -> GENERAL;
        };
    }
}
