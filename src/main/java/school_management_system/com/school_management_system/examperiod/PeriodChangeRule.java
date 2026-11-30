package school_management_system.com.school_management_system.examperiod;

import java.time.LocalDate;

/** Another module's objection to new exam period dates. */
public interface PeriodChangeRule {

    void assertDatesAllowed(Long examPeriodId, LocalDate startDate, LocalDate endDate);
}
