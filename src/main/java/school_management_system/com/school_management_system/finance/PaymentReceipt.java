package school_management_system.com.school_management_system.finance;

import java.math.BigDecimal;
import java.time.LocalDate;

import school_management_system.com.school_management_system.invoice.PaymentMethod;

public record PaymentReceipt(
        String receiptNumber,
        boolean reversal,
        String studentName,
        String studentNumber,
        Long invoiceId,
        String invoiceDescription,
        BigDecimal amount,
        LocalDate paidDate,
        PaymentMethod method,
        String reference,
        String reason,
        BigDecimal returnedSince,
        BigDecimal invoiceTotal,
        BigDecimal invoiceBalance) {
}
