package school_management_system.com.school_management_system.lifecycle;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface StudentStatusChangeRepository extends JpaRepository<StudentStatusChange, Long> {

    List<StudentStatusChange> findByStudent_IdOrderByIdAsc(Long studentId);

    /** True once the status has ever changed, as opposed to only the record of creation. */
    boolean existsByStudent_IdAndFromStatusIsNotNull(Long studentId);
}
