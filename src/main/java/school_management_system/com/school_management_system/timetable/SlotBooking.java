package school_management_system.com.school_management_system.timetable;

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
        String room) {
}
