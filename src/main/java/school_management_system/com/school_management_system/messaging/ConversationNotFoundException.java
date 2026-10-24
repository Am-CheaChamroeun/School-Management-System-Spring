package school_management_system.com.school_management_system.messaging;

import school_management_system.com.school_management_system.common.exception.ResourceNotFoundException;

public class ConversationNotFoundException extends ResourceNotFoundException {

    public ConversationNotFoundException(Long id) {
        super("Conversation not found: " + id);
    }
}
