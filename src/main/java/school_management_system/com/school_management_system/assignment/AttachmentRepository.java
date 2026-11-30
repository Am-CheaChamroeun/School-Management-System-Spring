package school_management_system.com.school_management_system.assignment;

import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.Query;
import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface AttachmentRepository extends JpaRepository<Attachment, Long> {

    List<Attachment> findByAssignmentIdOrderByIdAsc(Long assignmentId);

    List<Attachment> findBySubmissionIdOrderByIdAsc(Long submissionId);

    long countByAssignmentId(Long assignmentId);

    long countBySubmissionIdAndAttempt(Long submissionId, Integer attempt);

    /** Which of these keys an attachment still points to. */
    @Query("select a.storageKey from Attachment a where a.storageKey in :keys")
    List<String> findStoredKeys(@Param("keys") Collection<String> keys);
}
