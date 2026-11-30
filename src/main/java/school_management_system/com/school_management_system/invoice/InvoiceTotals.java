package school_management_system.com.school_management_system.invoice;

import java.math.BigDecimal;

/** A count of invoices and the money still owed on them (zero when there are none). */
public record InvoiceTotals(long count, BigDecimal balance) {

    public InvoiceTotals {
        balance = balance == null ? BigDecimal.ZERO : balance;
    }
}
