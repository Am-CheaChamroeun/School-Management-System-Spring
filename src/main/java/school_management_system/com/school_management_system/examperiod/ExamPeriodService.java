package school_management_system.com.school_management_system.examperiod;

import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;

public interface ExamPeriodService {

    @PreAuthorize("hasRole('ADMIN')")
    ExamPeriodResponse create(ExamPeriodRequest request);

    ExamPeriodResponse getById(Long id);

    List<ExamPeriodResponse> getAll(Long termId);

    @PreAuthorize("hasRole('ADMIN')")
    ExamPeriodResponse update(Long id, ExamPeriodRequest request);

    @PreAuthorize("hasRole('ADMIN')")
    void delete(Long id);
}
