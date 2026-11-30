package school_management_system.com.school_management_system.holiday;

import java.time.LocalDate;

/** Something already booked on dates that are about to become a holiday. */
public interface HolidayRule {

    void assertNothingBooked(LocalDate from, LocalDate to);
}
