package school_management_system.com.school_management_system.checkin;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CheckInRepository extends JpaRepository<CheckIn, Long> {

    Optional<CheckIn> findByStudent_IdAndCheckOutTimeIsNull(Long studentId);

    Optional<CheckIn> findByTeacher_IdAndCheckOutTimeIsNull(Long teacherId);

    Page<CheckIn> findByStudent_Id(Long studentId, Pageable pageable);

    Page<CheckIn> findByTeacher_Id(Long teacherId, Pageable pageable);
}
