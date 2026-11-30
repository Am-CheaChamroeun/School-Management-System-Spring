package school_management_system.com.school_management_system.assignment;

import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.DecimalMin;
import java.math.BigDecimal;
import java.time.LocalDate;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class AssignmentRequest {

    @NotNull(message = "subjectId is required")
    private Long subjectId;

    @NotNull(message = "teacherId is required")
    private Long teacherId;

    @NotBlank(message = "title is required")
    @Size(max = 255, message = "title must be at most 255 characters")
    private String title;

    @Size(max = 2000, message = "description must be at most 2000 characters")
    private String description;

    @NotNull(message = "dueDate is required")
    private LocalDate dueDate;

    /** On creation only: keep hidden from students until published. */
    private Boolean draft;

    @DecimalMin(value = "0.01", message = "maxScore must be above zero")
    @Digits(integer = 4, fraction = 2)
    private BigDecimal maxScore;
}
