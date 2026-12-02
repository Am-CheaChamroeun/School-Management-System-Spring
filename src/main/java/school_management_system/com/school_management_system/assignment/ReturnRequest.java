package school_management_system.com.school_management_system.assignment;

import java.time.LocalDate;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ReturnRequest(
        @NotBlank(message = "feedback is required") @Size(max = 2000) String feedback,
        LocalDate resubmitBy) {
}
