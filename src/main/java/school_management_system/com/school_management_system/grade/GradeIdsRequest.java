package school_management_system.com.school_management_system.grade;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record GradeIdsRequest(
        @NotEmpty(message = "gradeIds must not be empty") @Size(max = 500) List<@NotNull Long> gradeIds,
        @Schema(description = "Required to return or unlock grades") @Size(max = 500) String reason) {
}
