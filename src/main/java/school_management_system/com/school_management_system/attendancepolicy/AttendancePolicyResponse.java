package school_management_system.com.school_management_system.attendancepolicy;

public record AttendancePolicyResponse(
        boolean notifyOnAbsence, Integer absenceThreshold, Integer lateThreshold, Integer teacherEditWindowDays) {
}
