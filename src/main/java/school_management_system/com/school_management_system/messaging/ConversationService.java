package school_management_system.com.school_management_system.messaging;

import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;

import school_management_system.com.school_management_system.common.response.PageResponse;
import school_management_system.com.school_management_system.subject.TeacherSummary;

public interface ConversationService {

    @PreAuthorize("hasAnyRole('PARENT', 'TEACHER')")
    ConversationResponse start(StartConversationRequest request);

    @PreAuthorize("hasAnyRole('ADMIN', 'PARENT', 'TEACHER')")
    PageResponse<ConversationResponse> getMine(int page, int size);

    @PreAuthorize("hasRole('PARENT')")
    List<TeacherSummary> getContacts(Long studentId);

    @PreAuthorize("hasAnyRole('ADMIN', 'PARENT', 'TEACHER')")
    PageResponse<MessageResponse> getMessages(Long conversationId, int page, int size);

    // ADMIN deliberately left out: admin can read any conversation but never post in one.
    @PreAuthorize("hasAnyRole('PARENT', 'TEACHER')")
    MessageResponse sendMessage(Long conversationId, SendMessageRequest request);

    @PreAuthorize("hasAnyRole('PARENT', 'TEACHER')")
    void markAsRead(Long conversationId);
}
