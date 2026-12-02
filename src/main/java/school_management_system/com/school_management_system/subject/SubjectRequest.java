package school_management_system.com.school_management_system.subject;

import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class SubjectRequest {
    @NotBlank(message = "name is required")
    @Size(max = 255, message = "name must be at most 255 characters")
    private String name;

    @NotBlank(message = "code is required")
    @Size(max = 255, message = "code must be at most 255 characters")
    private String code;

    private Integer credits;
}
