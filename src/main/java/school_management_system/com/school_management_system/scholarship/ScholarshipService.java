package school_management_system.com.school_management_system.scholarship;

import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;

import school_management_system.com.school_management_system.invoice.AdjustmentResponse;

public interface ScholarshipService {

    @PreAuthorize("hasRole('ADMIN')")
    ScholarshipResponse create(ScholarshipRequest request);

    @PreAuthorize("hasRole('ADMIN')")
    ScholarshipResponse update(Long id, ScholarshipRequest request);

    @PreAuthorize("hasRole('ADMIN')")
    List<ScholarshipResponse> getAll();

    @PreAuthorize("hasRole('ADMIN')")
    AwardResponse award(Long studentId, AwardRequest request);

    @PreAuthorize("hasAnyRole('ADMIN', 'STUDENT', 'PARENT')")
    List<AwardResponse> getAwards(Long studentId);

    @PreAuthorize("hasRole('ADMIN')")
    AwardResponse revoke(Long studentId, Long awardId, RevokeRequest request);

    @PreAuthorize("hasRole('ADMIN')")
    List<AdjustmentResponse> applyToInvoice(Long invoiceId);
}
