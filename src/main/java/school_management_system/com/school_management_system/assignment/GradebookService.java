package school_management_system.com.school_management_system.assignment;

import org.springframework.security.access.prepost.PreAuthorize;

public interface GradebookService {

    /**
     * Copies marked submissions into the gradebook as drafts, to go through the
     * usual review and publication. Safe to repeat: published and locked grades
     * are never changed here.
     */
    @PreAuthorize("hasAnyRole('ADMIN', 'TEACHER')")
    GradebookResponse send(Long assignmentId, GradebookRequest request);
}
