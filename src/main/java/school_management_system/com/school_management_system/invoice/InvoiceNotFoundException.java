package school_management_system.com.school_management_system.invoice;

import school_management_system.com.school_management_system.common.exception.ResourceNotFoundException;

public class InvoiceNotFoundException extends ResourceNotFoundException {

    public InvoiceNotFoundException(Long id) {
        super("Invoice not found: " + id);
    }
}
