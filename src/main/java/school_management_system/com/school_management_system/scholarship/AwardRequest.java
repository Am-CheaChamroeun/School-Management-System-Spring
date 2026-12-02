package school_management_system.com.school_management_system.scholarship;

import java.time.LocalDate;

import jakarta.validation.constraints.NotNull;

public record AwardRequest(
        @NotNull(message = "scholarshipId is required") Long scholarshipId,
        @NotNull(message = "validFrom is required") LocalDate validFrom,
        LocalDate validTo) {
}
