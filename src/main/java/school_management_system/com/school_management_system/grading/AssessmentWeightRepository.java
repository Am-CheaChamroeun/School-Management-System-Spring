package school_management_system.com.school_management_system.grading;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface AssessmentWeightRepository extends JpaRepository<AssessmentWeight, Long> {

    List<AssessmentWeight> findByTermIdOrderByIdAsc(Long termId);

    List<AssessmentWeight> findByTermIdIn(Collection<Long> termIds);
}
