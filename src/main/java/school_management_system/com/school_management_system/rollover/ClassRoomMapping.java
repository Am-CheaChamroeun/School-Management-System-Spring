package school_management_system.com.school_management_system.rollover;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class ClassRoomMapping {

    @NotNull(message = "fromClassRoomId is required")
    private Long fromClassRoomId;

    @NotNull(message = "toClassRoomId is required")
    private Long toClassRoomId;
}
