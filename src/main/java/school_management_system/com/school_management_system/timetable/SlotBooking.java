package school_management_system.com.school_management_system.timetable;

import java.time.LocalDate;
import java.time.DayOfWeek;
import java.time.LocalTime;

/** A weekly slot as it is about to be saved. {@code slotId} is null for a new one. */
public record SlotBooking(
        Long slotId,
        DayOfWeek day,
        LocalTime startTime,
        LocalTime endTime,
        Long classRoomId,
        Long teacherId,
        String room,
        LocalDate validFrom,
        LocalDate validTo) {

    /** Is the slot in force on that date? */
    public boolean covers(LocalDate date) {
        return (validFrom == null || !date.isBefore(validFrom)) && (validTo == null || !date.isAfter(validTo));
    }
}
