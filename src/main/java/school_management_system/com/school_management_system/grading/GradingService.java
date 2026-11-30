package school_management_system.com.school_management_system.grading;

import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;

public interface GradingService {

    List<GradingScaleResponse> getScales();

    /** A null year means the default scale. */
    @PreAuthorize("hasRole('ADMIN')")
    GradingScaleResponse saveScale(Long academicYearId, GradingScaleRequest request);

    @PreAuthorize("hasRole('ADMIN')")
    void deleteYearScale(Long academicYearId);

    List<AssessmentWeightsResponse> getWeights(Long termId);

    @PreAuthorize("hasRole('ADMIN')")
    AssessmentWeightsResponse saveWeights(Long termId, AssessmentWeightsRequest request);

    @PreAuthorize("hasRole('ADMIN')")
    void deleteWeights(Long termId, Long subjectId);
}
