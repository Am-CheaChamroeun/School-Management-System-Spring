package school_management_system.com.school_management_system.lifecycle;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ClassRoomMembershipRepository extends JpaRepository<ClassRoomMembership, Long> {

    List<ClassRoomMembership> findByStudent_IdOrderByIdAsc(Long studentId);

    Optional<ClassRoomMembership> findByStudent_IdAndEndDateIsNull(Long studentId);

    long countByStudent_Id(Long studentId);
}
