package school_management_system.com.school_management_system.room;

/** Another module's check that a room is still big enough for what is booked into it. */
public interface RoomSeatingRule {

    /** The largest number of people any booking needs the room to hold. */
    long seatsNeeded(Long roomId);
}
