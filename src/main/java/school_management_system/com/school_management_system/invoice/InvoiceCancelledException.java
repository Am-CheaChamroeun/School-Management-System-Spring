package school_management_system.com.school_management_system.invoice;

public class InvoiceCancelledException extends RuntimeException {

    public InvoiceCancelledException(Long invoiceId) {
        super("Invoice " + invoiceId + " is cancelled and can no longer accept payments");
    }
}
