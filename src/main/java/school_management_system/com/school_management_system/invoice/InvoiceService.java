package school_management_system.com.school_management_system.invoice;

import school_management_system.com.school_management_system.common.response.PageResponse;

public interface InvoiceService {

    InvoiceResponse create(InvoiceRequest request);

    InvoiceResponse getById(Long id);

    PageResponse<InvoiceResponse> getAll(int page, int size);

    InvoiceResponse update(Long id, InvoiceRequest request);

    void delete(Long id);
}
