package school_management_system.com.school_management_system.attendance;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AttendanceRepository extends JpaRepository<Attendance, Long> {

    Page<Attendance> findByEnrollment_Student_Id(Long studentId, Pageable pageable);

    Page<Attendance> findByEnrollment_Student_IdIn(Collection<Long> studentIds, Pageable pageable);

    long countByEnrollment_Student_Id(Long studentId);

    long countByEnrollment_Student_IdAndStatus(Long studentId, AttendanceStatus status);

    long countByAttendanceDateBetween(LocalDate startInclusive, LocalDate endInclusive);

    long countByAttendanceDateBetweenAndStatus(LocalDate startInclusive, LocalDate endInclusive, AttendanceStatus status);

    long countByEnrollment_Student_ClassRoom_IdAndAttendanceDateBetween(
            Long classRoomId, LocalDate startInclusive, LocalDate endInclusive);

    long countByEnrollment_Student_ClassRoom_IdAndAttendanceDateBetweenAndStatus(
            Long classRoomId, LocalDate startInclusive, LocalDate endInclusive, AttendanceStatus status);

    List<Attendance> findByEnrollment_Student_IdAndAttendanceDateBetweenAndStatus(
            Long studentId, LocalDate startInclusive, LocalDate endInclusive, AttendanceStatus status);
}
