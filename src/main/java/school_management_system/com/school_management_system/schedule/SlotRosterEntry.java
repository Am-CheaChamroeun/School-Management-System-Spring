package school_management_system.com.school_management_system.schedule;

import school_management_system.com.school_management_system.attendance.AttendanceStatus;
import school_management_system.com.school_management_system.enrollment.StudentSummary;

/** One pupil of a lesson; the attendance fields are null until it has been taken. */
public record SlotRosterEntry(
        Long enrollmentId,
        String studentNumber,
        StudentSummary student,
        Long attendanceId,
        AttendanceStatus attendanceStatus) {
}
