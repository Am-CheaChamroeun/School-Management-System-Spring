package school_management_system.com.school_management_system.attendancesummary;

import java.util.Collection;
import java.util.Map;
import java.util.stream.Collectors;

import school_management_system.com.school_management_system.attendance.Attendance;
import school_management_system.com.school_management_system.attendance.AttendanceStatus;

/** The rate counts students who were present on time, matching the other reports. */
public record AttendanceCounts(long present, long late, long excused, long absent, long total, Double presentRate) {

    static AttendanceCounts of(Collection<Attendance> records) {
        Map<AttendanceStatus, Long> byStatus = records.stream()
                .collect(Collectors.groupingBy(Attendance::getStatus, Collectors.counting()));
        long present = byStatus.getOrDefault(AttendanceStatus.PRESENT, 0L);
        long total = records.size();
        return new AttendanceCounts(present,
                byStatus.getOrDefault(AttendanceStatus.LATE, 0L),
                byStatus.getOrDefault(AttendanceStatus.EXCUSED, 0L),
                byStatus.getOrDefault(AttendanceStatus.ABSENT, 0L),
                total,
                total == 0 ? null : Math.round(present * 10000.0 / total) / 100.0);
    }
}
