package school_management_system.com.school_management_system.dashboard;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import school_management_system.com.school_management_system.calendar.CalendarEvent;
import school_management_system.com.school_management_system.user.Role;

/**
 * What is waiting for the caller. Which counts appear depends on the role;
 * outstandingBalance is empty for teachers.
 */
public record OverviewResponse(
        Role role,
        long unreadNotifications,
        Map<String, Long> waiting,
        BigDecimal outstandingBalance,
        List<CalendarEvent> nextSevenDays) {
}
