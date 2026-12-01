package school_management_system.com.school_management_system.timetable;

import java.time.LocalDate;

import jakarta.validation.constraints.NotNull;

/** Ends a weekly slot while keeping it on record. */
public record EndTimetableRequest(@NotNull(message = "lastDate is required") LocalDate lastDate) {
}
