package school_management_system.com.school_management_system.leave;

import java.time.LocalDate;

/** Cover or invigilation already given to a teacher for dates they now ask to be away. */
public interface TeacherDutyRule {

    void assertNoDuties(Long teacherId, LocalDate from, LocalDate to);
}
