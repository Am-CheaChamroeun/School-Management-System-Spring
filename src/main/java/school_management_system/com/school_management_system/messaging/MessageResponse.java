package school_management_system.com.school_management_system.messaging;

import java.time.LocalDateTime;

import lombok.Data;
import school_management_system.com.school_management_system.user.Role;

@Data
public class MessageResponse {
    private Long id;
    private Role senderRole;
    private boolean sentByMe;
    private String body;
    private LocalDateTime sentAt;
}
