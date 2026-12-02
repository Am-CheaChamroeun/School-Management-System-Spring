package school_management_system.com.school_management_system.schedule;

import school_management_system.com.school_management_system.enrollment.StudentSummary;

public record RosterEntry(Long enrollmentId, StudentSummary student) {
}
