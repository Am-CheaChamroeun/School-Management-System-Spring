package school_management_system.com.school_management_system.classroom;

import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Data;

@Data
public class ClassRoomRequest {

    @NotBlank(message = "name is required")
    @Size(max = 255, message = "name must be at most 255 characters")
    private String name;

    @NotNull(message = "gradeLevel is required")
    @Positive(message = "gradeLevel must be positive")
    private Integer gradeLevel;

    @NotNull(message = "capacity is required")
    @Positive(message = "capacity must be positive")
    private Integer capacity;

    private Long teacherId;
}
