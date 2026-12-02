package school_management_system.com.school_management_system.holiday;

import java.util.List;
import java.time.LocalDate;

import org.springframework.data.jpa.repository.JpaRepository;

public interface HolidayRepository extends JpaRepository<Holiday, Long> {

    boolean existsByStartDateLessThanEqualAndEndDateGreaterThanEqual(LocalDate onOrAfterStart, LocalDate onOrBeforeEnd);

    List<Holiday> findByStartDateLessThanEqualAndEndDateGreaterThanEqual(LocalDate startsBy, LocalDate endsAfter);
}
