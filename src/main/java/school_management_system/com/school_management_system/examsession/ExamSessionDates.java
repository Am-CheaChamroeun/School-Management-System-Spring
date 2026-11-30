package school_management_system.com.school_management_system.examsession;

import java.time.LocalDate;

import org.springframework.stereotype.Component;

import school_management_system.com.school_management_system.common.exception.ApiException;
import school_management_system.com.school_management_system.examperiod.PeriodChangeRule;

@Component
class ExamSessionDates implements PeriodChangeRule {

    private final ExamSessionRepository examSessionRepository;

    ExamSessionDates(ExamSessionRepository examSessionRepository) {
        this.examSessionRepository = examSessionRepository;
    }

    @Override
    public void assertDatesAllowed(Long examPeriodId, LocalDate startDate, LocalDate endDate) {
        long outside = examSessionRepository.countOutside(examPeriodId, startDate, endDate);
        if (outside > 0) {
            throw ApiException.conflict(outside + " exam session(s) would fall outside the new dates");
        }
    }
}
