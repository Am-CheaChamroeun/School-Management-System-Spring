package school_management_system.com.school_management_system.attendance;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.stereotype.Component;

import school_management_system.com.school_management_system.common.security.CurrentUserProvider;

/** Keeps what every attendance record said before it was changed. */
@Component
public class AttendanceJournal {

    private final AttendanceHistoryRepository historyRepository;
    private final CurrentUserProvider currentUserProvider;
    private final Clock clock;

    public AttendanceJournal(
            AttendanceHistoryRepository historyRepository,
            CurrentUserProvider currentUserProvider,
            Clock clock) {
        this.historyRepository = historyRepository;
        this.currentUserProvider = currentUserProvider;
        this.clock = clock;
    }

    /** Call after the record has been changed, passing what it was before. */
    public void changed(Attendance attendance, AttendanceAction action,
            LocalDate oldDate, AttendanceStatus oldStatus, String reason) {
        AttendanceHistoryEntry entry = entry(attendance, action, oldDate, oldStatus, reason);
        entry.setNewDate(attendance.getAttendanceDate());
        entry.setNewStatus(attendance.getStatus());
        historyRepository.save(entry);
    }

    public void deleted(Attendance attendance) {
        historyRepository.save(entry(attendance, AttendanceAction.DELETED,
                attendance.getAttendanceDate(), attendance.getStatus(), null));
    }

    List<AttendanceHistoryResponse> historyOf(Long attendanceId) {
        return historyRepository.findByAttendanceIdOrderByIdAsc(attendanceId).stream()
                .map(entry -> new AttendanceHistoryResponse(entry.getAction(), entry.getOldDate(),
                        entry.getNewDate(), entry.getOldStatus(), entry.getNewStatus(), entry.getReason(),
                        entry.getChangedBy(), entry.getChangedAt()))
                .toList();
    }

    private AttendanceHistoryEntry entry(Attendance attendance, AttendanceAction action,
            LocalDate oldDate, AttendanceStatus oldStatus, String reason) {
        AttendanceHistoryEntry entry = new AttendanceHistoryEntry();
        entry.setAttendanceId(attendance.getId());
        entry.setEnrollmentId(attendance.getEnrollment().getId());
        entry.setAction(action);
        entry.setOldDate(oldDate);
        entry.setOldStatus(oldStatus);
        entry.setReason(reason);
        entry.setChangedBy(currentUserProvider.getUserIdOrNull());
        entry.setChangedAt(LocalDateTime.now(clock));
        return entry;
    }
}
