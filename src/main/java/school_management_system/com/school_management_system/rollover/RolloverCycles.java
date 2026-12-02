package school_management_system.com.school_management_system.rollover;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Collection;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

import org.springframework.stereotype.Component;

import school_management_system.com.school_management_system.academicyear.AcademicYear;
import school_management_system.com.school_management_system.academicyear.AcademicYearRepository;
import school_management_system.com.school_management_system.academicyear.AcademicYearStatus;
import school_management_system.com.school_management_system.common.exception.ApiException;

/**
 * Decides which "cycle" a rollover belongs to, and who has already been moved in
 * it. A cycle is the academic year being finished, so a school year that ends in
 * January is still one cycle. Schools that keep no recent academic year use the
 * calendar year.
 */
@Component
class RolloverCycles {

    /** How long before a year ends it may be rolled over without naming it. */
    private static final int EARLY_DAYS = 31;

    /** A year that ended longer ago than this is never chosen automatically. */
    private static final int RECENT_DAYS = 183;

    private final AcademicYearRepository academicYearRepository;
    private final RolloverRecordRepository rolloverRecordRepository;
    private final Clock clock;

    RolloverCycles(AcademicYearRepository academicYearRepository,
            RolloverRecordRepository rolloverRecordRepository, Clock clock) {
        this.academicYearRepository = academicYearRepository;
        this.rolloverRecordRepository = rolloverRecordRepository;
        this.clock = clock;
    }

    record Cycle(String key, AcademicYear year) {
    }

    Cycle resolve(Long academicYearId) {
        if (academicYearId != null) {
            AcademicYear year = academicYearRepository.findById(academicYearId)
                    .orElseThrow(() -> ApiException.notFound("Academic year " + academicYearId + " was not found"));
            if (year.getStatus() == AcademicYearStatus.PLANNED) {
                throw ApiException.conflict("Academic year " + year.getName()
                        + " has not been activated, so it cannot be rolled over");
            }
            return of(year);
        }
        LocalDate today = LocalDate.now(clock);
        Optional<AcademicYear> recent = academicYearRepository.findAllByOrderByStartDateAscIdAsc().stream()
                .filter(year -> year.getStatus() != AcademicYearStatus.PLANNED)
                .filter(year -> !year.getStartDate().isAfter(today))
                .filter(year -> !year.getEndDate().isBefore(today.minusDays(RECENT_DAYS)))
                .reduce((earlier, later) -> later);
        if (recent.isEmpty()) {
            return new Cycle(String.valueOf(today.getYear()), null);
        }
        AcademicYear latest = recent.get();
        if (latest.getEndDate().isAfter(today.plusDays(EARLY_DAYS))) {
            throw ApiException.badRequest("State academicYearId: " + latest.getName() + " does not end until "
                    + latest.getEndDate() + ", so it is unclear which year is being rolled over");
        }
        return of(latest);
    }

    Set<Long> processed(Cycle cycle, Collection<Long> studentIds) {
        if (studentIds.isEmpty()) {
            return Set.of();
        }
        Set<Long> processed = new HashSet<>(rolloverRecordRepository.findProcessedStudentIds(cycle.key(), studentIds));
        if (cycle.year() != null) {
            // Rollovers recorded by calendar year, before cycles followed academic years.
            LocalDate end = cycle.year().getEndDate();
            processed.addAll(rolloverRecordRepository.findProcessedByCalendarCycle(studentIds,
                    end.minusDays(92).atStartOfDay(), end.plusDays(184).atStartOfDay()));
        }
        return processed;
    }

    private static Cycle of(AcademicYear year) {
        return new Cycle("AY-" + year.getId(), year);
    }
}
