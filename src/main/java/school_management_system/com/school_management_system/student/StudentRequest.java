package school_management_system.com.school_management_system.student;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.PastOrPresent;
import java.time.LocalDate;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Past;
import lombok.Data;

@Data
public class StudentRequest {

    @NotBlank(message = "firstName is required")
    @Size(max = 255, message = "firstName must be at most 255 characters")
    @Schema(example = "Dara")
    private String firstName;

    @NotBlank(message = "lastName is required")
    @Size(max = 255, message = "lastName must be at most 255 characters")
    @Schema(example = "Demo")
    private String lastName;

    @NotBlank(message = "email is required")
    @Email(message = "email must be valid")
    @Size(max = 255, message = "email must be at most 255 characters")
    @Schema(example = "dara.student@demo.invalid")
    private String email;

    @Past(message = "dateOfBirth must be in the past")
    @Schema(example = "2013-03-15")
    private LocalDate dateOfBirth;

    @Size(max = 50, message = "phoneNumber must be at most 50 characters")
    private String phoneNumber;

    @Schema(example = "1")
    private Long classRoomId;

    @PastOrPresent(message = "admissionDate cannot be in the future")
    @Schema(example = "2026-01-05")
    private LocalDate admissionDate;
}
