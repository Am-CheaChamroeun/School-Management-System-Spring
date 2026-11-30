package school_management_system.com.school_management_system.attendance;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record AttendanceHistoryResponse(
        AttendanceAction action,
        LocalDate oldDate,
        LocalDate newDate,
        AttendanceStatus oldStatus,
        AttendanceStatus newStatus,
        String reason,
        Long changedByUserId,
        LocalDateTime changedAt) {
}
