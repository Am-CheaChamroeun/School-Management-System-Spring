package school_management_system.com.school_management_system.announcement;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class AnnouncementRequest {

    @NotBlank(message = "title is required")
    @Size(max = 150, message = "title must be at most 150 characters")
    private String title;

    @NotBlank(message = "body is required")
    @Size(max = 2000, message = "body must be at most 2000 characters")
    private String body;

    @NotNull(message = "audience is required")
    private AnnouncementAudience audience;

    // Required when audience is CLASSROOM, must be empty otherwise.
    private Long classRoomId;

    private boolean pinned;
}
