package school_management_system.com.school_management_system.assignment;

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
    private String title;

    private String description;

    @NotNull(message = "dueDate is required")
    private LocalDate dueDate;
}
