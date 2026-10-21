package school_management_system.com.school_management_system.invoice;

import org.springframework.security.access.prepost.PreAuthorize;

import school_management_system.com.school_management_system.common.response.PageResponse;

public interface InvoiceService {

    @PreAuthorize("hasRole('ADMIN')")
    InvoiceResponse create(InvoiceRequest request);

    InvoiceResponse getById(Long id);

    PageResponse<InvoiceResponse> getAll(int page, int size);

    @PreAuthorize("hasRole('ADMIN')")
    InvoiceResponse update(Long id, InvoiceRequest request);

    @PreAuthorize("hasRole('ADMIN')")
    void delete(Long id);
}
