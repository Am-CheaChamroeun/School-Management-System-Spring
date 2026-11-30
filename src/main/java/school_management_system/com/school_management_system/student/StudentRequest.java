package school_management_system.com.school_management_system.student;

import java.time.LocalDate;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Past;
import lombok.Data;

@Data
public class StudentRequest {

    @NotBlank(message = "firstName is required")
    private String firstName;

    @NotBlank(message = "lastName is required")
    private String lastName;

    @NotBlank(message = "email is required")
    @Email(message = "email must be valid")
    private String email;

    @Past(message = "dateOfBirth must be in the past")
    private LocalDate dateOfBirth;

    private String phoneNumber;

    private Long classRoomId;
}
