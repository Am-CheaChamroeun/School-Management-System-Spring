package school_management_system.com.school_management_system.grade;

import jakarta.validation.constraints.Size;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class GradeRequest {

    @NotNull(message = "enrollmentId is required")
    private Long enrollmentId;

    @NotNull(message = "examType is required")
    private ExamType examType;

    @NotNull(message = "score is required")
    @Min(value = 0, message = "score must be between 0 and 100")
    @Max(value = 100, message = "score must be between 0 and 100")
    private Integer score;

    @NotNull(message = "examDate is required")
    private LocalDate examDate;

    @Schema(description = "On creation: keep the grade hidden from students until published")
    private Boolean draft;

    @Schema(description = "Required when correcting a published grade")
    @Size(max = 500)
    private String reason;
}
