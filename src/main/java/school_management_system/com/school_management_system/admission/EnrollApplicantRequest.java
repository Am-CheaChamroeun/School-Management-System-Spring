package school_management_system.com.school_management_system.admission;

import java.time.LocalDate;

import jakarta.validation.constraints.PastOrPresent;

public record EnrollApplicantRequest(
        Long classRoomId,
        @PastOrPresent(message = "admissionDate cannot be in the future") LocalDate admissionDate) {
}
