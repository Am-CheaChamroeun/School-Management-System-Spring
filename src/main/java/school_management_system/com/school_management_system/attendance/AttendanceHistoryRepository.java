package school_management_system.com.school_management_system.attendance;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface AttendanceHistoryRepository extends JpaRepository<AttendanceHistoryEntry, Long> {

    List<AttendanceHistoryEntry> findByAttendanceIdOrderByIdAsc(Long attendanceId);
}
