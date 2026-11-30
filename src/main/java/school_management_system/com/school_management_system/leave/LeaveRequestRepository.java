package school_management_system.com.school_management_system.leave;

import java.time.LocalDate;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LeaveRequestRepository extends JpaRepository<LeaveRequest, Long> {

    boolean existsByTeacher_IdAndStatusAndStartDateLessThanEqualAndEndDateGreaterThanEqual(
            Long teacherId, LeaveRequestStatus status, LocalDate startsOnOrBefore, LocalDate endsOnOrAfter);

    Page<LeaveRequest> findByStudent_Id(Long studentId, Pageable pageable);

    Page<LeaveRequest> findByTeacher_Id(Long teacherId, Pageable pageable);

    Page<LeaveRequest> findByStatus(LeaveRequestStatus status, Pageable pageable);

    Page<LeaveRequest> findByStudent_ClassRoom_HomeroomTeacher_Id(Long teacherId, Pageable pageable);

    Page<LeaveRequest> findByStudent_ClassRoom_HomeroomTeacher_IdAndStatus(
            Long teacherId, LeaveRequestStatus status, Pageable pageable);
}
