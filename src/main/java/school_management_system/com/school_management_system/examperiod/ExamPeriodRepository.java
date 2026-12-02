package school_management_system.com.school_management_system.examperiod;

import java.time.LocalDate;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ExamPeriodRepository extends JpaRepository<ExamPeriod, Long> {

    List<ExamPeriod> findByTerm_Id(Long termId);

    List<ExamPeriod> findByStartDateLessThanEqualAndEndDateGreaterThanEqual(LocalDate startsBy, LocalDate endsAfter);
}
