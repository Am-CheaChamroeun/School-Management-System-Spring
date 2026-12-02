package school_management_system.com.school_management_system.scholarship;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import school_management_system.com.school_management_system.common.security.CurrentUserProvider;
import school_management_system.com.school_management_system.installment.InstallmentSchedule;
import school_management_system.com.school_management_system.invoice.AdjustmentType;
import school_management_system.com.school_management_system.invoice.Invoice;
import school_management_system.com.school_management_system.invoice.InvoiceAdjustment;
import school_management_system.com.school_management_system.invoice.InvoiceAdjustmentRepository;
import school_management_system.com.school_management_system.invoice.InvoiceStatus;

/**
 * Turns a student's awards into invoice adjustments. Each award is applied to an
 * invoice at most once, and never takes the total below what is already paid.
 */
@Component
public class ScholarshipApplier {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private final StudentScholarshipRepository awardRepository;
    private final InvoiceAdjustmentRepository adjustmentRepository;
    private final InstallmentSchedule installmentSchedule;
    private final CurrentUserProvider currentUserProvider;
    private final Clock clock;

    public ScholarshipApplier(
            StudentScholarshipRepository awardRepository,
            InvoiceAdjustmentRepository adjustmentRepository,
            InstallmentSchedule installmentSchedule,
            CurrentUserProvider currentUserProvider,
            Clock clock) {
        this.awardRepository = awardRepository;
        this.adjustmentRepository = adjustmentRepository;
        this.installmentSchedule = installmentSchedule;
        this.currentUserProvider = currentUserProvider;
        this.clock = clock;
    }

    /** The invoices must be locked, or new in the current transaction. */
    @Transactional
    public List<InvoiceAdjustment> apply(Collection<Invoice> invoices) {
        if (invoices.isEmpty()) {
            return List.of();
        }
        Map<Long, List<StudentScholarship>> awards = awardRepository
                .findByStudent_IdInAndRevokedAtIsNullOrderByIdAsc(
                        invoices.stream().map(invoice -> invoice.getStudent().getId()).distinct().toList())
                .stream()
                .collect(Collectors.groupingBy(award -> award.getStudent().getId()));
        List<InvoiceAdjustment> applied = new ArrayList<>();
        for (Invoice invoice : invoices) {
            if (invoice.getStatus() == InvoiceStatus.CANCELLED) {
                continue;
            }
            // An award counts if it was valid when the invoice was issued.
            LocalDate issued = invoice.getCreatedAt() != null
                    ? invoice.getCreatedAt().toLocalDate() : LocalDate.now(clock);
            for (StudentScholarship award : awards.getOrDefault(invoice.getStudent().getId(), List.of())) {
                if (award.getScholarship().isActive() && award.covers(issued)) {
                    apply(invoice, award, applied);
                }
            }
        }
        return applied;
    }

    private void apply(Invoice invoice, StudentScholarship award, List<InvoiceAdjustment> applied) {
        String key = "scholarship-" + award.getId() + "-" + invoice.getId();
        if (adjustmentRepository.findByIdempotencyKey(key).isPresent()) {
            return;
        }
        Scholarship scholarship = award.getScholarship();
        BigDecimal reduction = scholarship.getMode() == AwardMode.PERCENT
                ? invoice.getAmount().multiply(scholarship.getValue()).divide(HUNDRED, 2, RoundingMode.HALF_UP)
                : scholarship.getValue();
        reduction = reduction.min(invoice.netAmount().subtract(invoice.getPaidAmount()));
        if (reduction.signum() <= 0) {
            return;
        }

        InvoiceAdjustment adjustment = new InvoiceAdjustment();
        adjustment.setInvoice(invoice);
        adjustment.setType(scholarship.getType() == ScholarshipType.SCHOLARSHIP
                ? AdjustmentType.SCHOLARSHIP : AdjustmentType.DISCOUNT);
        adjustment.setAmount(reduction.negate());
        adjustment.setReason(scholarship.getName());
        adjustment.setIdempotencyKey(key);
        adjustment.setCreatedBy(currentUserProvider.getUserIdOrNull());
        applied.add(adjustmentRepository.save(adjustment));

        invoice.setAdjustmentAmount(invoice.getAdjustmentAmount().subtract(reduction));
        installmentSchedule.refreshDueDate(invoice);
        invoice.recalculateStatus(LocalDate.now(clock));
    }
}
