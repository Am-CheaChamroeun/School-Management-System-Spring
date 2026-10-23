package school_management_system.com.school_management_system.enrollment;

import java.time.LocalDate;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class EnrollmentRequest {

    @NotNull(message = "studentId is required")
    private Long studentId;

    @NotNull(message = "subjectId is required")
    private Long subjectId;

    @NotNull(message = "termId is required")
    private Long termId;

    @NotNull(message = "enrolledDate is required")
    private LocalDate enrolledDate;

    @NotNull(message = "status is required")
    private EnrollmentStatus status;
}
