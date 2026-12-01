package school_management_system.com.school_management_system.gradeappeal;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record GradeAppealDecisionRequest(
        @NotBlank(message = "note is required")
        @Size(max = 1000, message = "note must be at most 1000 characters") String note) {
}
