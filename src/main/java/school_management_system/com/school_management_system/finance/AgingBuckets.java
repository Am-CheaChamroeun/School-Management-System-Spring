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

    static AgingBuckets of(BigDecimal amount, long daysLate) {
        BigDecimal zero = BigDecimal.ZERO;
        return new AgingBuckets(
                daysLate <= 0 ? amount : zero,
                daysLate >= 1 && daysLate <= 30 ? amount : zero,
                daysLate >= 31 && daysLate <= 60 ? amount : zero,
                daysLate >= 61 && daysLate <= 90 ? amount : zero,
                daysLate > 90 ? amount : zero,
                amount);
    }

    AgingBuckets plus(AgingBuckets other) {
        return new AgingBuckets(notYetDue.add(other.notYetDue), days1To30.add(other.days1To30),
                days31To60.add(other.days31To60), days61To90.add(other.days61To90),
                over90Days.add(other.over90Days), total.add(other.total));
    }
}
