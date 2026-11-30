package school_management_system.com.school_management_system.timetable;

/** A booking on particular dates that the weekly timetable must not run over. */
public interface TimetableChangeRule {

    /** Refuses a slot that would clash with a dated booking from today onwards. */
    void assertCanSave(SlotBooking slot);

    /** Refuses to move or delete a slot that dated bookings still depend on. */
    default void assertCanMove(Long slotId) {
    }
}
