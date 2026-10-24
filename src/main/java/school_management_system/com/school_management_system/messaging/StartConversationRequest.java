package school_management_system.com.school_management_system.messaging;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class StartConversationRequest {

    @NotNull(message = "studentId is required")
    private Long studentId;

    // A parent fills in teacherId; a teacher fills in guardianId.
    private Long teacherId;
    private Long guardianId;

    @NotBlank(message = "subject is required")
    @Size(max = 150, message = "subject must be at most 150 characters")
    private String subject;

    @NotBlank(message = "body is required")
    @Size(max = 2000, message = "body must be at most 2000 characters")
    private String body;
}
