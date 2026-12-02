package school_management_system.com.school_management_system.lifecycle;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface HomeroomAssignmentRepository extends JpaRepository<HomeroomAssignment, Long> {

    List<HomeroomAssignment> findByClassRoom_IdOrderByIdAsc(Long classRoomId);

    Optional<HomeroomAssignment> findByClassRoom_IdAndEndDateIsNull(Long classRoomId);
}
