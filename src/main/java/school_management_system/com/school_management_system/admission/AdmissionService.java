package school_management_system.com.school_management_system.admission;

import org.springframework.security.access.prepost.PreAuthorize;

import school_management_system.com.school_management_system.common.response.PageResponse;

public interface AdmissionService {

    @PreAuthorize("hasRole('ADMIN')")
    AdmissionResponse create(AdmissionRequest request);

    @PreAuthorize("hasRole('ADMIN')")
    AdmissionResponse getById(Long id);

    @PreAuthorize("hasRole('ADMIN')")
    PageResponse<AdmissionResponse> getAll(AdmissionStatus status, int page, int size);

    @PreAuthorize("hasRole('ADMIN')")
    AdmissionResponse startReview(Long id);

    @PreAuthorize("hasRole('ADMIN')")
    AdmissionResponse accept(Long id, DecisionRequest request);

    @PreAuthorize("hasRole('ADMIN')")
    AdmissionResponse reject(Long id, DecisionRequest request);

    @PreAuthorize("hasRole('ADMIN')")
    AdmissionResponse withdraw(Long id, DecisionRequest request);

    @PreAuthorize("hasRole('ADMIN')")
    AdmissionResponse enroll(Long id, EnrollApplicantRequest request);
}
