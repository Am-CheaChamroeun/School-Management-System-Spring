package school_management_system.com.school_management_system.calendar;

import java.time.LocalDate;
import java.time.LocalTime;

/** One entry. Times are empty for all-day entries; studentId is set on payments. */
public record CalendarEvent(
        CalendarEventType type,
        LocalDate date,
        LocalDate endDate,
        LocalTime startTime,
        LocalTime endTime,
        String title,
        Long referenceId,
        Long studentId) {

    static CalendarEvent allDay(CalendarEventType type, LocalDate from, LocalDate to, String title, Long id) {
        return new CalendarEvent(type, from, to, null, null, title, id, null);
    }
}
