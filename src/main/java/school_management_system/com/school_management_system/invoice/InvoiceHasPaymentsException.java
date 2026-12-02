package school_management_system.com.school_management_system.invoice;

public class InvoiceHasPaymentsException extends RuntimeException {

    public InvoiceHasPaymentsException(Long invoiceId) {
        super("Invoice " + invoiceId + " has payments or adjustments recorded against it and cannot be deleted; cancel it instead");
    }
}
