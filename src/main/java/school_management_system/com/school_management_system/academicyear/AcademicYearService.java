package school_management_system.com.school_management_system.academicyear;

import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;

public interface AcademicYearService {

    @PreAuthorize("hasRole('ADMIN')")
    AcademicYearResponse create(AcademicYearRequest request);

    AcademicYearResponse getById(Long id);

    List<AcademicYearResponse> getAll();

    @PreAuthorize("hasRole('ADMIN')")
    AcademicYearResponse update(Long id, AcademicYearRequest request);

    @PreAuthorize("hasRole('ADMIN')")
    void delete(Long id);

    @PreAuthorize("hasRole('ADMIN')")
    AcademicYearResponse addTerm(Long id, Long termId);

    @PreAuthorize("hasRole('ADMIN')")
    AcademicYearResponse activate(Long id);

    @PreAuthorize("hasRole('ADMIN')")
    ClosureCheckResponse checkClosure(Long id);

    @PreAuthorize("hasRole('ADMIN')")
    AcademicYearResponse close(Long id);
}
