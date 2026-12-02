package school_management_system.com.school_management_system.lifecycle;

import java.time.LocalDate;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;

public record TransferRequest(
        @NotNull(message = "classRoomId is required") Long classRoomId,
        @PastOrPresent(message = "effectiveDate cannot be in the future") LocalDate effectiveDate,
        @NotBlank(message = "reason is required") @Size(max = 500) String reason) {
}
