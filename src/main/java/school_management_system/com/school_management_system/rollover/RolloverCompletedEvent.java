package school_management_system.com.school_management_system.rollover;

import java.util.List;

/**
 * Plain data, not Student entities - the listener runs async, after this
 * request's Hibernate session is gone (same reason as GradePostedEvent).
 */
public record RolloverCompletedEvent(List<Entry> entries) {

    // newClassRoomName is null when the student graduated.
    public record Entry(Long studentId, Long studentUserId, String firstName, String newClassRoomName) {
    }
}
