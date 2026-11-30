package school_management_system.com.school_management_system.installment;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.springframework.stereotype.Component;

import school_management_system.com.school_management_system.invoice.Invoice;
import school_management_system.com.school_management_system.invoice.InvoiceStatus;

/**
 * How an invoice's money spreads over its plan. Payments fill the oldest
 * installment first. The invoice's own due date follows the next unpaid one, so
 * "overdue" means an installment is late.
 */
@Component
public class InstallmentSchedule {

    private final InstallmentRepository repository;

    public InstallmentSchedule(InstallmentRepository repository) {
        this.repository = repository;
    }

    /** Call with the invoice locked, after its money changed and before its status is recalculated. */
    public void refreshDueDate(Invoice invoice) {
        List<Installment> plan =
                repository.findByInvoiceIdAndSupersededAtIsNullOrderBySequenceAsc(invoice.getId());
        if (plan.isEmpty()) {
            return;
        }
        LocalDate next = nextDueDate(lines(invoice, plan, LocalDate.MIN));
        if (!next.equals(invoice.getDueDate())) {
            invoice.setDueDate(next);
            invoice.setOverdueNotifiedAt(null);
        }
    }

    public boolean hasPlan(Long invoiceId) {
        return repository.existsByInvoiceIdAndSupersededAtIsNull(invoiceId);
    }

    static LocalDate nextDueDate(List<InstallmentLine> lines) {
        return lines.stream()
                .filter(line -> line.remaining().signum() > 0)
                .findFirst()
                .orElse(lines.get(lines.size() - 1))
                .dueDate();
    }

    /**
     * Adjustments made after the plan was agreed change the last installments:
     * extra charges are added to the final one, reductions come off the end.
     */
    public static List<InstallmentLine> lines(Invoice invoice, List<Installment> plan, LocalDate today) {
        BigDecimal[] amounts = plan.stream().map(Installment::getAmount).toArray(BigDecimal[]::new);
        BigDecimal difference = invoice.netAmount()
                .subtract(Arrays.stream(amounts).reduce(BigDecimal.ZERO, BigDecimal::add));
        if (difference.signum() > 0) {
            amounts[amounts.length - 1] = amounts[amounts.length - 1].add(difference);
        }
        for (int i = amounts.length - 1; i >= 0 && difference.signum() < 0; i--) {
            BigDecimal reduction = amounts[i].min(difference.negate());
            amounts[i] = amounts[i].subtract(reduction);
            difference = difference.add(reduction);
        }

        BigDecimal unallocated = invoice.getPaidAmount();
        List<InstallmentLine> lines = new ArrayList<>();
        for (int i = 0; i < amounts.length; i++) {
            Installment installment = plan.get(i);
            BigDecimal paid = unallocated.min(amounts[i]);
            unallocated = unallocated.subtract(paid);
            BigDecimal remaining = amounts[i].subtract(paid);
            InstallmentStatus status;
            if (invoice.getStatus() == InvoiceStatus.CANCELLED) {
                status = InstallmentStatus.CANCELLED;
            } else if (remaining.signum() == 0) {
                status = InstallmentStatus.PAID;
            } else if (installment.getDueDate().isBefore(today)) {
                status = InstallmentStatus.OVERDUE;
            } else if (paid.signum() > 0) {
                status = InstallmentStatus.PARTIAL;
            } else {
                status = InstallmentStatus.DUE;
            }
            lines.add(new InstallmentLine(
                    installment.getSequence(), installment.getDueDate(), amounts[i], paid, remaining, status));
        }
        return lines;
    }
}
