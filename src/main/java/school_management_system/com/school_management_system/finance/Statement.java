package school_management_system.com.school_management_system.finance;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record Statement(
        Long studentId,
        String studentName,
        String studentNumber,
        LocalDate from,
        LocalDate to,
        BigDecimal openingBalance,
        List<Line> lines,
        BigDecimal closingBalance) {

    public enum LineType {
        INVOICE,
        ADJUSTMENT,
        PAYMENT,
        REVERSAL,
        CANCELLATION
    }

    /** A positive amount increases what is owed. */
    public record Line(LocalDate date, LineType type, Long invoiceId, String description, BigDecimal amount,
            BigDecimal balance) {
    }
}
