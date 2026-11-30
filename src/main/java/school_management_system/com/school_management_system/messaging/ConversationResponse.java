package school_management_system.com.school_management_system.messaging;

import java.time.LocalDateTime;

import lombok.Data;
import school_management_system.com.school_management_system.enrollment.StudentSummary;
import school_management_system.com.school_management_system.guardian.GuardianSummary;
import school_management_system.com.school_management_system.subject.TeacherSummary;

@Data
public class ConversationResponse {
    private Long id;
    private StudentSummary student;
    private GuardianSummary guardian;
    private TeacherSummary teacher;
    private String subject;
    private LocalDateTime createdAt;
    private LocalDateTime lastMessageAt;
    // Messages from the other side you haven't marked as read. Always 0 for admin.
    private long unreadCount;
}
