package school_management_system.com.school_management_system.finance;

import java.math.BigDecimal;
import java.time.LocalDate;

import school_management_system.com.school_management_system.invoice.Payment;
import school_management_system.com.school_management_system.invoice.PaymentKind;
import school_management_system.com.school_management_system.invoice.PaymentMethod;
import school_management_system.com.school_management_system.invoice.ReceiptNumbers;
import school_management_system.com.school_management_system.student.Student;

public record PaymentRecord(
        Long paymentId, String receiptNumber, Long invoiceId, Long studentId, String studentName,
        BigDecimal amount, LocalDate paidDate, PaymentMethod method, PaymentKind kind, String reference) {

    static PaymentRecord from(Payment payment) {
        Student student = payment.getInvoice().getStudent();
        return new PaymentRecord(payment.getId(), ReceiptNumbers.of(payment), payment.getInvoice().getId(),
                student.getId(), student.getFirstName() + " " + student.getLastName(), payment.getAmount(),
                payment.getPaidDate(), payment.getMethod(), payment.getKind(), payment.getReference());
    }
}
