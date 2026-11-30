package school_management_system.com.school_management_system.messaging;

/**
 * A Spring Data "projection": the query returns just these two columns per
 * conversation, not whole Message entities.
 */
public interface UnreadCount {

    Long getConversationId();

    Long getUnreadCount();
}
