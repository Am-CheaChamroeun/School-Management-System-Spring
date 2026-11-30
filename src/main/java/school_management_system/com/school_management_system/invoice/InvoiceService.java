package school_management_system.com.school_management_system.invoice;

import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;

import school_management_system.com.school_management_system.common.response.PageResponse;

public interface InvoiceService {

    @PreAuthorize("hasRole('ADMIN')")
    InvoiceResponse create(InvoiceRequest request);

    @PreAuthorize("hasAnyRole('ADMIN', 'STUDENT', 'PARENT')")
    InvoiceResponse getById(Long id);

    @PreAuthorize("hasAnyRole('ADMIN', 'STUDENT', 'PARENT')")
    PageResponse<InvoiceResponse> getAll(int page, int size);

    @PreAuthorize("hasRole('ADMIN')")
    InvoiceResponse update(Long id, InvoiceRequest request);

    @PreAuthorize("hasRole('ADMIN')")
    InvoiceResponse cancel(Long id, CancelInvoiceRequest request);

    @PreAuthorize("hasRole('ADMIN')")
    AdjustmentResponse addAdjustment(Long id, AdjustmentRequest request);

    @PreAuthorize("hasAnyRole('ADMIN', 'STUDENT', 'PARENT')")
    List<AdjustmentResponse> getAdjustments(Long id);

    @PreAuthorize("hasRole('ADMIN')")
    void delete(Long id);
}
