package school_management_system.com.school_management_system.assignment;

import org.springframework.data.jpa.repository.EntityGraph;
import java.util.List;
import java.time.LocalDate;
import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.Query;
import java.util.Optional;
import java.util.Collection;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AssignmentRepository extends JpaRepository<Assignment, Long> {

    Page<Assignment> findBySubject_IdIn(Collection<Long> subjectIds, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from Assignment a where a.id = :id")
    Optional<Assignment> findByIdForUpdate(@Param("id") Long id);

    Page<Assignment> findBySubject_IdInAndStatus(
            Collection<Long> subjectIds, AssignmentStatus status, Pageable pageable);

    /** Published work in the teacher's subjects, plus everything the teacher wrote. */
    @Query("""
            select a from Assignment a
            where a.teacher.id = :teacherId
               or (a.status = :published and a.subject.id in :subjectIds)
            """)
    Page<Assignment> findForTeacher(@Param("teacherId") Long teacherId,
            @Param("subjectIds") Collection<Long> subjectIds,
            @Param("published") AssignmentStatus published, Pageable pageable);

    @EntityGraph(attributePaths = {"subject", "teacher"})
    List<Assignment> findByStatusAndDueDateBetween(AssignmentStatus status, LocalDate from, LocalDate to);
}
