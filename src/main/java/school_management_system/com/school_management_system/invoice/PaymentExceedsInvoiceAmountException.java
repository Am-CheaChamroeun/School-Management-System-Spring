package school_management_system.com.school_management_system.invoice;

import java.math.BigDecimal;

public class PaymentExceedsInvoiceAmountException extends RuntimeException {

    public PaymentExceedsInvoiceAmountException(Long invoiceId, BigDecimal attemptedTotal, BigDecimal invoiceAmount) {
        super("Payment would bring invoice " + invoiceId + "'s total paid to " + attemptedTotal
                + ", which exceeds its amount of " + invoiceAmount);
    }
}
