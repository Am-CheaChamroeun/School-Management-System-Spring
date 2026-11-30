package school_management_system.com.school_management_system.announcement;

import java.time.LocalDateTime;

import lombok.Data;
import school_management_system.com.school_management_system.student.ClassRoomSummary;
import school_management_system.com.school_management_system.user.Role;

@Data
public class AnnouncementResponse {
    private Long id;
    private String title;
    private String body;
    private AnnouncementAudience audience;
    private ClassRoomSummary classRoom;
    private Role authorRole;
    private boolean pinned;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
