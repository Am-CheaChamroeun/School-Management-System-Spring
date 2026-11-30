package school_management_system.com.school_management_system.announcement;

/**
 * Plain data rather than the Announcement entity, for the same reason as
 * GradePostedEvent: the listener runs async, after this request's Hibernate
 * session may already be closed.
 */
public record AnnouncementPublishedEvent(
        String title,
        AnnouncementAudience audience,
        Long classRoomId,
        Long authorUserId) {
}
