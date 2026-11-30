package school_management_system.com.school_management_system.assignment;

import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Page;
import java.util.Optional;
import java.math.BigDecimal;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface SubmissionRepository extends JpaRepository<Submission, Long> {

    List<Submission> findByAssignment_Id(Long assignmentId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Submission s where s.assignment.id = :assignmentId and s.student.id = :studentId")
    Optional<Submission> findForUpdate(
            @Param("assignmentId") Long assignmentId, @Param("studentId") Long studentId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Submission s where s.id = :id")
    Optional<Submission> findByIdForUpdate(@Param("id") Long id);

    Optional<Submission> findByAssignment_IdAndStudent_Id(Long assignmentId, Long studentId);

    @EntityGraph(attributePaths = {"assignment", "student"})
    Page<Submission> findByStudent_Id(Long studentId, Pageable pageable);

    boolean existsByAssignment_Id(Long assignmentId);

    @Query("select max(s.score) from Submission s where s.assignment.id = :assignmentId")
    BigDecimal findHighestScore(@Param("assignmentId") Long assignmentId);
}
