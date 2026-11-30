package school_management_system.com.school_management_system.attendance;

import java.util.List;

/** Records now saying a student was absent or late. Handled inside the same transaction. */
public record AttendanceMarkedEvent(List<Attendance> records) {
}
