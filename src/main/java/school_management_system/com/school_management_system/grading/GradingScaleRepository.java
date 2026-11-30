package school_management_system.com.school_management_system.grading;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface GradingScaleRepository extends JpaRepository<GradingScale, Long> {

    Optional<GradingScale> findByAcademicYearId(Long academicYearId);

    Optional<GradingScale> findByAcademicYearIdIsNull();

    List<GradingScale> findAllByOrderByIdAsc();
}
