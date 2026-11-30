package school_management_system.com.school_management_system.finance;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * What was billed and reduced in a period (by the date it was recorded, leaving
 * out cancelled invoices) beside what was collected.
 */
public record RevenueReport(
        LocalDate from,
        LocalDate to,
        BigDecimal billed,
        BigDecimal extraCharges,
        BigDecimal discounts,
        BigDecimal scholarships,
        BigDecimal credits,
        BigDecimal netBilled,
        BigDecimal collected) {
}
