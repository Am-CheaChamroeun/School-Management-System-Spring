package school_management_system.com.school_management_system.room;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record RoomRequest(
        @NotBlank(message = "name is required") @Size(max = 100) String name,
        @NotNull(message = "capacity is required") @Min(1) Integer capacity) {
}
