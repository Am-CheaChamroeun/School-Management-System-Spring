package school_management_system.com.school_management_system.assignment;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface AttachmentRepository extends JpaRepository<Attachment, Long> {

    List<Attachment> findByAssignmentIdOrderByIdAsc(Long assignmentId);

    List<Attachment> findBySubmissionIdOrderByIdAsc(Long submissionId);

    long countByAssignmentId(Long assignmentId);

    long countBySubmissionIdAndAttempt(Long submissionId, Integer attempt);
}
