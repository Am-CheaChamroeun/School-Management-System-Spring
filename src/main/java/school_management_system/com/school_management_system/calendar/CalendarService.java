package school_management_system.com.school_management_system.calendar;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

public interface CalendarService {

    /** Entries between the dates (both included, at most 31 days) that concern the caller. */
    List<CalendarEvent> getEvents(LocalDate from, LocalDate to, Set<CalendarEventType> types);
}
