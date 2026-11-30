package school_management_system.com.school_management_system.grade;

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
}
