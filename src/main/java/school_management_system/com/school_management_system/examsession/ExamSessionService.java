package school_management_system.com.school_management_system.examsession;

import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;

public interface ExamSessionService {

    /** Students and parents see only their own classrooms' exams. */
    List<ExamSessionResponse> getAll(Long examPeriodId);

    @PreAuthorize("hasRole('ADMIN')")
    ExamSessionResponse create(ExamSessionRequest request);

    @PreAuthorize("hasRole('ADMIN')")
    ExamSessionResponse update(Long id, ExamSessionRequest request);

    @PreAuthorize("hasRole('ADMIN')")
    void delete(Long id);
}
