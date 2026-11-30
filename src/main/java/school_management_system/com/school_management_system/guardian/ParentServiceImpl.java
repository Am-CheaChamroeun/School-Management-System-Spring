package school_management_system.com.school_management_system.guardian;

import org.springframework.transaction.annotation.Transactional;
import org.springframework.stereotype.Service;

import school_management_system.com.school_management_system.common.security.CurrentUserProvider;
import school_management_system.com.school_management_system.student.StudentService;

@Service
public class ParentServiceImpl implements ParentService {

    private final CurrentUserProvider currentUserProvider;
    private final StudentService studentService;

    public ParentServiceImpl(CurrentUserProvider currentUserProvider, StudentService studentService) {
        this.currentUserProvider = currentUserProvider;
        this.studentService = studentService;
    }

    @Override
    @Transactional(readOnly = true)
    public ParentMeResponse getMe() {
        ParentMeResponse response = new ParentMeResponse();
        response.setChildren(
                currentUserProvider.getOwnStudentIds().stream()
                        .map(studentService::getSummaryForGuardian)
                        .toList());
        return response;
    }
}
