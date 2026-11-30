package school_management_system.com.school_management_system.dashboard;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import school_management_system.com.school_management_system.calendar.CalendarService;
import school_management_system.com.school_management_system.common.security.CurrentUserProvider;
import school_management_system.com.school_management_system.user.UserPrincipal;

@Service
public class OverviewServiceImpl implements OverviewService {

    private final OverviewCounts counts;
    private final CalendarService calendarService;
    private final CurrentUserProvider currentUserProvider;
    private final Clock clock;

    public OverviewServiceImpl(OverviewCounts counts, CalendarService calendarService,
            CurrentUserProvider currentUserProvider, Clock clock) {
        this.counts = counts;
        this.calendarService = calendarService;
        this.currentUserProvider = currentUserProvider;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public OverviewResponse getOwn() {
        UserPrincipal principal = currentUserProvider.getPrincipal();
        LocalDate today = LocalDate.now(clock);
        Map<String, Long> waiting;
        BigDecimal outstanding = null;
        switch (principal.getRole()) {
            case ADMIN -> {
                waiting = counts.forAdministrator();
                outstanding = counts.outstanding(null);
            }
            case TEACHER -> waiting = counts.forTeacher(currentUserProvider.getOwnTeacherId());
            default -> {
                Set<Long> studentIds = currentUserProvider.isStudent()
                        ? Set.of(currentUserProvider.getOwnStudentId())
                        : currentUserProvider.getOwnStudentIds();
                waiting = counts.forStudents(studentIds, today);
                outstanding = counts.outstanding(studentIds);
            }
        }
        return new OverviewResponse(principal.getRole(), counts.unread(principal.getId()), waiting, outstanding,
                calendarService.getEvents(today, today.plusDays(6), Set.of()));
    }
}
