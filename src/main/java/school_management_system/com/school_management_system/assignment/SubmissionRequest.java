package school_management_system.com.school_management_system.assignment;

import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class SubmissionRequest {

    @NotBlank(message = "content is required")
    @Size(max = 4000, message = "content must be at most 4000 characters")
    private String content;
}
