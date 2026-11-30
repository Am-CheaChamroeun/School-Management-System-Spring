package school_management_system.com.school_management_system.teacher;

import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class TeacherRequest {

    @NotBlank(message = "firstName is required")
    @Size(max = 255, message = "firstName must be at most 255 characters")
    private String firstName;

    @NotBlank(message = "lastName is required")
    @Size(max = 255, message = "lastName must be at most 255 characters")
    private String lastName;

    @NotBlank(message = "email is required")
    @Email(message = "email must be valid")
    @Size(max = 255, message = "email must be at most 255 characters")
    private String email;

    @Size(max = 50, message = "phoneNumber must be at most 50 characters")
    private String phoneNumber;
}
