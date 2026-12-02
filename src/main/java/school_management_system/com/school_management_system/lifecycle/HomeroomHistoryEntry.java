package school_management_system.com.school_management_system.lifecycle;

import java.time.LocalDate;

import school_management_system.com.school_management_system.subject.TeacherSummary;

public record HomeroomHistoryEntry(
        TeacherSummary teacher, LocalDate startDate, LocalDate endDate, boolean startDateEstimated) {
}
