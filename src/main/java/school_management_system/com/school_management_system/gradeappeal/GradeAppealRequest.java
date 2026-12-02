package school_management_system.com.school_management_system.gradeappeal;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record GradeAppealRequest(
        @NotNull(message = "gradeId is required") Long gradeId,
        @NotBlank(message = "reason is required")
        @Size(max = 1000, message = "reason must be at most 1000 characters") String reason) {
}
