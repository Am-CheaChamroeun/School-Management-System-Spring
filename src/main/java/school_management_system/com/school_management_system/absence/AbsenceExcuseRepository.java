package school_management_system.com.school_management_system.absence;

import java.util.Collection;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AbsenceExcuseRepository extends JpaRepository<AbsenceExcuse, Long> {

    Page<AbsenceExcuse> findByGuardian_IdAndStudent_IdIn(Long guardianId, Collection<Long> studentIds,
            Pageable pageable);

    Page<AbsenceExcuse> findByStatus(AbsenceExcuseStatus status, Pageable pageable);

    Page<AbsenceExcuse> findByStudent_ClassRoom_HomeroomTeacher_Id(Long teacherId, Pageable pageable);

    Page<AbsenceExcuse> findByStudent_ClassRoom_HomeroomTeacher_IdAndStatus(
            Long teacherId, AbsenceExcuseStatus status, Pageable pageable);
}
