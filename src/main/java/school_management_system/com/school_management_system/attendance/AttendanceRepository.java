package school_management_system.com.school_management_system.attendance;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AttendanceRepository extends JpaRepository<Attendance, Long> {

    Page<Attendance> findByEnrollment_Student_Id(Long studentId, Pageable pageable);

    long countByEnrollment_Student_Id(Long studentId);

    long countByEnrollment_Student_IdAndStatus(Long studentId, AttendanceStatus status);
}
