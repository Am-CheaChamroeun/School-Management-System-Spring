package school_management_system.com.school_management_system.messaging;

import java.util.Collection;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * The unread queries rely on one rule kept by the service: sending a message
 * also moves the sender's own read marker up to it. So "sent after my read
 * marker" can only ever match messages from the other side.
 *
 * Each query counts a whole inbox page at once, instead of one COUNT per
 * conversation.
 */
public interface MessageRepository extends JpaRepository<Message, Long> {

    Page<Message> findByConversation_Id(Long conversationId, Pageable pageable);

    @Query("""
            SELECT c.id AS conversationId, COUNT(m) AS unreadCount
            FROM Message m JOIN m.conversation c
            WHERE c.id IN :conversationIds
              AND (c.guardianLastReadAt IS NULL OR m.sentAt > c.guardianLastReadAt)
            GROUP BY c.id
            """)
    List<UnreadCount> countUnreadForGuardian(@Param("conversationIds") Collection<Long> conversationIds);

    @Query("""
            SELECT c.id AS conversationId, COUNT(m) AS unreadCount
            FROM Message m JOIN m.conversation c
            WHERE c.id IN :conversationIds
              AND (c.teacherLastReadAt IS NULL OR m.sentAt > c.teacherLastReadAt)
            GROUP BY c.id
            """)
    List<UnreadCount> countUnreadForTeacher(@Param("conversationIds") Collection<Long> conversationIds);
}
