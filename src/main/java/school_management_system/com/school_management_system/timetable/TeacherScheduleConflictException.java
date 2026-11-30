package school_management_system.com.school_management_system.timetable;

import java.time.DayOfWeek;
import java.time.LocalTime;

public class TeacherScheduleConflictException extends RuntimeException {

    public TeacherScheduleConflictException(
            Long teacherId, DayOfWeek dayOfWeek, LocalTime conflictStart, LocalTime conflictEnd) {
        super("Teacher " + teacherId + " is already booked on " + dayOfWeek
                + " from " + conflictStart + " to " + conflictEnd);
    }
}
