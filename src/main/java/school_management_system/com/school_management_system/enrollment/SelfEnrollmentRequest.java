package school_management_system.com.school_management_system.enrollment;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class SelfEnrollmentRequest {

    @NotNull(message = "subjectId is required")
    private Long subjectId;
}
