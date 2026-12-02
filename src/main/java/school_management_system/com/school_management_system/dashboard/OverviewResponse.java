package school_management_system.com.school_management_system.dashboard;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import school_management_system.com.school_management_system.calendar.CalendarEvent;
import school_management_system.com.school_management_system.schedule.LessonResponse;
import school_management_system.com.school_management_system.user.Role;

/**
 * What is waiting for the caller. Which counts appear depends on the role;
 * outstandingBalance is empty for teachers, todayLessons is empty for
 * administrators, and students (the caller, or a parent's children) is empty for
 * staff.
 */
public record OverviewResponse(
        Role role,
        long unreadNotifications,
        Map<String, Long> waiting,
        BigDecimal outstandingBalance,
        List<LessonResponse> todayLessons,
        List<StudentOverview> students,
        List<CalendarEvent> nextSevenDays) {
}
