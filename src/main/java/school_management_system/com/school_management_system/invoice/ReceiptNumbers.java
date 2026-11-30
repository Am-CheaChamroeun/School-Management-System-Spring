package school_management_system.com.school_management_system.invoice;

public final class ReceiptNumbers {

    private ReceiptNumbers() {
    }

    /** RCPT-year-id for money received, RVSL-year-id for money given back. */
    public static String of(Payment payment) {
        if (payment.getId() == null || payment.getPaidDate() == null) {
            return null;
        }
        String prefix = payment.getKind() == PaymentKind.REVERSAL ? "RVSL" : "RCPT";
        return "%s-%d-%06d".formatted(prefix, payment.getPaidDate().getYear(), payment.getId());
    }
}
