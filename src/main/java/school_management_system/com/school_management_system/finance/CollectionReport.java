package school_management_system.com.school_management_system.finance;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import school_management_system.com.school_management_system.invoice.PaymentMethod;

/** Money received by payment date. Reversals are negative amounts returned. */
public record CollectionReport(
        LocalDate from,
        LocalDate to,
        BigDecimal received,
        BigDecimal reversed,
        BigDecimal net,
        List<MethodTotal> byMethod,
        List<MonthTotal> byMonth) {

    public record MethodTotal(PaymentMethod method, BigDecimal net, long transactions) {
    }

    public record MonthTotal(String month, BigDecimal net) {
    }
}
