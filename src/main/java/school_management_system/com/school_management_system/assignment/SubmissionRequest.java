package school_management_system.com.school_management_system.assignment;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class SubmissionRequest {

    @NotBlank(message = "content is required")
    private String content;
}
