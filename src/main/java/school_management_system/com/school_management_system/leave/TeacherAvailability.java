package school_management_system.com.school_management_system.leave;

import java.time.LocalDate;

import org.springframework.stereotype.Component;

import school_management_system.com.school_management_system.common.exception.ApiException;

/** Whether a teacher can be given a duty on a date. */
@Component
public class TeacherAvailability {

    private final LeaveRequestRepository leaveRequestRepository;

    public TeacherAvailability(LeaveRequestRepository leaveRequestRepository) {
        this.leaveRequestRepository = leaveRequestRepository;
    }

    public void assertNotOnLeave(Long teacherId, LocalDate date) {
        if (leaveRequestRepository.existsByTeacher_IdAndStatusAndStartDateLessThanEqualAndEndDateGreaterThanEqual(
                teacherId, LeaveRequestStatus.APPROVED, date, date)) {
            throw ApiException.conflict("The teacher is on approved leave on " + date);
        }
    }
}
