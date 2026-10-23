package school_management_system.com.school_management_system.enrollment;

import java.util.Collection;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EnrollmentRepository extends JpaRepository<Enrollment, Long> {

    Page<Enrollment> findByStudentId(Long studentId, Pageable pageable);

    List<Enrollment> findBySubject_IdInAndStatus(Collection<Long> subjectIds, EnrollmentStatus status);

    long countByStatus(EnrollmentStatus status);

    List<Enrollment> findByStudent_ClassRoom_Id(Long classRoomId);
}
