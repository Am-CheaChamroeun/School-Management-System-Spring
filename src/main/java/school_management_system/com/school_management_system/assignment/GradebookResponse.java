package school_management_system.com.school_management_system.assignment;

import java.util.List;

import school_management_system.com.school_management_system.enrollment.StudentSummary;

public record GradebookResponse(int created, int updated, int unchanged, List<Skipped> skipped) {

    public record Skipped(Long submissionId, StudentSummary student, String reason) {
    }
}
