package school_management_system.com.school_management_system.messaging;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class SendMessageRequest {

    @NotBlank(message = "body is required")
    @Size(max = 2000, message = "body must be at most 2000 characters")
    private String body;
}
