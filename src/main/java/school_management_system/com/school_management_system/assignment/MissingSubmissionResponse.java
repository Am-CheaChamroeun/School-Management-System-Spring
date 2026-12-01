package school_management_system.com.school_management_system.assignment;

import school_management_system.com.school_management_system.enrollment.StudentSummary;
import school_management_system.com.school_management_system.student.ClassRoomSummary;

public record MissingSubmissionResponse(StudentSummary student, ClassRoomSummary classRoom, boolean overdue) {
}
