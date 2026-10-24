package school_management_system.com.school_management_system.guardian;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface GuardianRepository extends JpaRepository<Guardian, Long> {

    Optional<Guardian> findByUserId(Long userId);

    List<Guardian> findByStudents_Id(Long studentId);

    List<Guardian> findByStudents_ClassRoom_Id(Long classRoomId);

    boolean existsByIdAndStudents_Id(Long guardianId, Long studentId);
}
