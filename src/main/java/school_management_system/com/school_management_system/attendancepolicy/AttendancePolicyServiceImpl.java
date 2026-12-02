package school_management_system.com.school_management_system.attendancepolicy;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AttendancePolicyServiceImpl implements AttendancePolicyService {

    private final AttendancePolicies policies;
    private final AttendancePolicyRepository repository;

    public AttendancePolicyServiceImpl(AttendancePolicies policies, AttendancePolicyRepository repository) {
        this.policies = policies;
        this.repository = repository;
    }

    @Override
    @Transactional(readOnly = true)
    public AttendancePolicyResponse get() {
        return toResponse(policies.current());
    }

    @Override
    @Transactional
    public AttendancePolicyResponse update(AttendancePolicyRequest request) {
        AttendancePolicy policy = policies.current();
        policy.setNotifyOnAbsence(request.notifyOnAbsence());
        policy.setAbsenceThreshold(request.absenceThreshold());
        policy.setLateThreshold(request.lateThreshold());
        policy.setTeacherEditWindowDays(request.teacherEditWindowDays());
        return toResponse(repository.save(policy));
    }

    private AttendancePolicyResponse toResponse(AttendancePolicy policy) {
        return new AttendancePolicyResponse(policy.isNotifyOnAbsence(), policy.getAbsenceThreshold(),
                policy.getLateThreshold(), policy.getTeacherEditWindowDays());
    }
}
