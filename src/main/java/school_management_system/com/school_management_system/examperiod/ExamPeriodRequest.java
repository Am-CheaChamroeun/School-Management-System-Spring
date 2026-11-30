package school_management_system.com.school_management_system.examperiod;

import java.time.LocalDate;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import school_management_system.com.school_management_system.grade.ExamType;

@Data
public class ExamPeriodRequest {

    @NotNull(message = "termId is required")
    private Long termId;

    @NotNull(message = "examType is required")
    private ExamType examType;

    @NotBlank(message = "name is required")
    private String name;

    @NotNull(message = "startDate is required")
    private LocalDate startDate;

    @NotNull(message = "endDate is required")
    private LocalDate endDate;
}
