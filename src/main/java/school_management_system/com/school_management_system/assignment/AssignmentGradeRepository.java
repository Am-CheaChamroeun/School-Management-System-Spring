package school_management_system.com.school_management_system.assignment;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface AssignmentGradeRepository extends JpaRepository<AssignmentGrade, Long> {

    Optional<AssignmentGrade> findBySubmissionId(Long submissionId);
}
