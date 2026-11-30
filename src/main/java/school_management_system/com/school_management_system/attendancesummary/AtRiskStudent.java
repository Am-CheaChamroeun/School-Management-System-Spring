package school_management_system.com.school_management_system.attendancesummary;

public record AtRiskStudent(
        Long studentId, String studentNumber, String studentName, long absences, long lateArrivals) {
}
