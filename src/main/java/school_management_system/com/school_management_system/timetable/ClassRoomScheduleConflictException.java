package school_management_system.com.school_management_system.timetable;

import java.time.DayOfWeek;
import java.time.LocalTime;

public class ClassRoomScheduleConflictException extends RuntimeException {

    public ClassRoomScheduleConflictException(
            Long classRoomId, DayOfWeek dayOfWeek, LocalTime conflictStart, LocalTime conflictEnd) {
        super("ClassRoom " + classRoomId + " is already booked on " + dayOfWeek
                + " from " + conflictStart + " to " + conflictEnd);
    }
}
