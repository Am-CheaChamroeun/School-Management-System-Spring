package school_management_system.com.school_management_system.schedule;

import java.time.LocalDate;
import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;

public interface ScheduleService {

    /** What each caller sees depends on their role; the filters are for administrators. */
    List<LessonResponse> getSchedule(LocalDate from, LocalDate to, Long classRoomId, Long teacherId);

    @PreAuthorize("hasRole('ADMIN')")
    LessonResponse createChange(LessonChangeRequest request);

    @PreAuthorize("hasRole('ADMIN')")
    void deleteChange(Long id);

    @PreAuthorize("hasAnyRole('ADMIN', 'TEACHER')")
    List<RosterEntry> getRoster(Long changeId);
}
