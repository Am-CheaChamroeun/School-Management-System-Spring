package school_management_system.com.school_management_system.emergencycontact;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface EmergencyContactRepository extends JpaRepository<EmergencyContact, Long> {

    List<EmergencyContact> findByStudent_IdOrderByPriorityAscIdAsc(Long studentId);

    Optional<EmergencyContact> findByIdAndStudent_Id(Long id, Long studentId);
}
