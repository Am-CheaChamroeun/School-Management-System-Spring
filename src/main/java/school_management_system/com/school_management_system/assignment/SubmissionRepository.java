package school_management_system.com.school_management_system.assignment;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface SubmissionRepository extends JpaRepository<Submission, Long> {

    List<Submission> findByAssignment_Id(Long assignmentId);

    boolean existsByAssignment_IdAndStudent_Id(Long assignmentId, Long studentId);
}
