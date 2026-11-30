package school_management_system.com.school_management_system.attendance;

public enum AttendanceStatus {
    PRESENT,
    ABSENT,
    LATE,
    // Set only by approving an AbsenceExcuse - never marked directly by a teacher.
    EXCUSED
}
