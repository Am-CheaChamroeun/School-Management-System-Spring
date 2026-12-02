package school_management_system.com.school_management_system.installment;

import org.springframework.security.access.prepost.PreAuthorize;

public interface InstallmentService {

    @PreAuthorize("hasAnyRole('ADMIN', 'STUDENT', 'PARENT')")
    InstallmentPlanResponse get(Long invoiceId);

    @PreAuthorize("hasRole('ADMIN')")
    InstallmentPlanResponse replace(Long invoiceId, InstallmentPlanRequest request);

    @PreAuthorize("hasRole('ADMIN')")
    void remove(Long invoiceId);
}
