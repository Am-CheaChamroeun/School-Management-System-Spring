package school_management_system.com.school_management_system.enrollment;

import java.util.Collection;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EnrollmentRepository extends JpaRepository<Enrollment, Long> {

    Page<Enrollment> findByStudentId(Long studentId, Pageable pageable);

    Page<Enrollment> findByStudent_IdIn(Collection<Long> studentIds, Pageable pageable);

    List<Enrollment> findBySubject_IdInAndStatusAndTerm_Id(
            Collection<Long> subjectIds, EnrollmentStatus status, Long termId);

    long countByStatusAndTerm_Id(EnrollmentStatus status, Long termId);

    List<Enrollment> findByStudent_ClassRoom_Id(Long classRoomId);

    List<Enrollment> findByStudent_IdAndTerm_Id(Long studentId, Long termId);

    boolean existsByStudent_IdAndSubject_IdAndTerm_Id(Long studentId, Long subjectId, Long termId);

    List<Enrollment> findByStudent_IdAndStatus(Long studentId, EnrollmentStatus status);
}
