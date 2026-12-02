package school_management_system.com.school_management_system.admission;

import java.time.LocalDate;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Size;

public record AdmissionRequest(
        Long academicYearId,
        @NotBlank(message = "firstName is required") @Size(max = 100) String firstName,
        @NotBlank(message = "lastName is required") @Size(max = 100) String lastName,
        @NotBlank(message = "email is required") @Email(message = "email must be valid") @Size(max = 255) String email,
        @Past(message = "dateOfBirth must be in the past") LocalDate dateOfBirth,
        @Size(max = 30) String phoneNumber,
        @NotNull(message = "desiredGradeLevel is required") @Min(1) @Max(12) Integer desiredGradeLevel,
        @NotBlank(message = "guardianName is required") @Size(max = 150) String guardianName,
        @NotBlank(message = "guardianRelationship is required") @Size(max = 50) String guardianRelationship,
        @NotBlank(message = "guardianPhoneNumber is required") @Size(max = 30) String guardianPhoneNumber,
        @Size(max = 1000) String notes) {
}
