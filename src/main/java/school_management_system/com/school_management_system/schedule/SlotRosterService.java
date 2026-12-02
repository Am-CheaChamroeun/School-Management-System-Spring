package school_management_system.com.school_management_system.schedule;

import java.time.LocalDate;
import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;

public interface SlotRosterService {

    /** The class list of a weekly slot on one of its dates (today when none is given). */
    @PreAuthorize("hasAnyRole('ADMIN', 'TEACHER')")
    List<SlotRosterEntry> getRoster(Long timetableId, LocalDate date);
}
