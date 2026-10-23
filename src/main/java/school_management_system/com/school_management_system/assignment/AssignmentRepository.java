package school_management_system.com.school_management_system.assignment;

import java.util.Collection;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AssignmentRepository extends JpaRepository<Assignment, Long> {

    Page<Assignment> findBySubject_IdIn(Collection<Long> subjectIds, Pageable pageable);
}
