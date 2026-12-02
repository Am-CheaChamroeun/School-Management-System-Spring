package school_management_system.com.school_management_system.finance;

import java.math.BigDecimal;

/** Unpaid money grouped by how late it is. */
public record AgingBuckets(
        BigDecimal notYetDue,
        BigDecimal days1To30,
        BigDecimal days31To60,
        BigDecimal days61To90,
        BigDecimal over90Days,
        BigDecimal total) {

    static final AgingBuckets NONE = new AgingBuckets(BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
            BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);
}
