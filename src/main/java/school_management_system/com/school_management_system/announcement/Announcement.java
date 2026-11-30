package school_management_system.com.school_management_system.announcement;

import java.time.LocalDateTime;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import school_management_system.com.school_management_system.classroom.ClassRoom;
import school_management_system.com.school_management_system.user.Role;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "announcements")
public class Announcement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String title;
    private String body;

    @Enumerated(EnumType.STRING)
    private AnnouncementAudience audience;

    // Only set when audience is CLASSROOM.
    @ManyToOne
    @JoinColumn(name = "class_room_id")
    private ClassRoom classRoom;

    private Long authorUserId;

    @Enumerated(EnumType.STRING)
    private Role authorRole;

    private boolean pinned;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
