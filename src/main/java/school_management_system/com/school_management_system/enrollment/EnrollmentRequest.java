package school_management_system.com.school_management_system.enrollment;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class EnrollmentRequest {

    @NotNull(message = "studentId is required")
    @Schema(example = "1")
    private Long studentId;

    @NotNull(message = "subjectId is required")
    @Schema(example = "1")
    private Long subjectId;

    @NotNull(message = "termId is required")
    @Schema(example = "1")
    private Long termId;

    @NotNull(message = "enrolledDate is required")
    @Schema(example = "2026-01-05")
    private LocalDate enrolledDate;

    @NotNull(message = "status is required")
    @Schema(example = "ACTIVE")
    private EnrollmentStatus status;
}
