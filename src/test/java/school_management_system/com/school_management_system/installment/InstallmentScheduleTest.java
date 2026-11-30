package school_management_system.com.school_management_system.installment;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;

import school_management_system.com.school_management_system.invoice.Invoice;
import school_management_system.com.school_management_system.invoice.InvoiceStatus;

class InstallmentScheduleTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 6, 15);

    @Test
    void paymentsFillTheOldestInstallmentFirst() {
        List<InstallmentLine> lines = InstallmentSchedule.lines(invoice("0", "50"), plan("40", "30", "30"), TODAY);

        assertThat(lines).extracting(InstallmentLine::status).containsExactly(
                InstallmentStatus.PAID, InstallmentStatus.PARTIAL, InstallmentStatus.DUE);
        assertThat(lines.get(1).remaining()).isEqualByComparingTo("20");
        assertThat(InstallmentSchedule.nextDueDate(lines)).isEqualTo(lines.get(1).dueDate());
    }

    @Test
    void anUnpaidPastInstallmentIsOverdue() {
        List<InstallmentLine> lines = InstallmentSchedule.lines(invoice("0", "10"), plan("40", "30", "30"), TODAY);

        assertThat(lines.get(0).status()).isEqualTo(InstallmentStatus.OVERDUE);
    }

    @Test
    void laterReductionsComeOffTheLastInstallments() {
        List<InstallmentLine> lines = InstallmentSchedule.lines(invoice("-45", "0"), plan("40", "30", "30"), TODAY);

        assertThat(lines).extracting(line -> line.amount().intValueExact()).containsExactly(40, 15, 0);
        assertThat(lines.get(2).status()).isEqualTo(InstallmentStatus.PAID);
    }

    @Test
    void laterChargesAreAddedToTheLastInstallment() {
        List<InstallmentLine> lines = InstallmentSchedule.lines(invoice("5", "0"), plan("40", "30", "30"), TODAY);

        assertThat(lines).extracting(line -> line.amount().intValueExact()).containsExactly(40, 30, 35);
    }

    private static Invoice invoice(String adjustment, String paid) {
        Invoice invoice = new Invoice();
        invoice.setAmount(new BigDecimal("100"));
        invoice.setAdjustmentAmount(new BigDecimal(adjustment));
        invoice.setPaidAmount(new BigDecimal(paid));
        invoice.setStatus(InvoiceStatus.UNPAID);
        return invoice;
    }

    /** Due dates a month apart, the first one already past. */
    private static List<Installment> plan(String... amounts) {
        return IntStream.range(0, amounts.length).mapToObj(i -> {
            Installment installment = new Installment();
            installment.setSequence(i + 1);
            installment.setDueDate(TODAY.minusDays(1).plusMonths(i));
            installment.setAmount(new BigDecimal(amounts[i]));
            return installment;
        }).toList();
    }
}
