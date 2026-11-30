package school_management_system.com.school_management_system.grade;

import java.util.Collection;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface GradeRepository extends JpaRepository<Grade, Long> {

    Page<Grade> findByEnrollment_Student_Id(Long studentId, Pageable pageable);

    Page<Grade> findByEnrollment_Student_IdIn(Collection<Long> studentIds, Pageable pageable);

    boolean existsByEnrollment_Id(Long enrollmentId);

    List<Grade> findByEnrollment_IdIn(Collection<Long> enrollmentIds);
}
