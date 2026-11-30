package school_management_system.com.school_management_system.installment;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import school_management_system.com.school_management_system.common.exception.ApiException;
import school_management_system.com.school_management_system.common.security.CurrentUserProvider;
import school_management_system.com.school_management_system.invoice.Invoice;
import school_management_system.com.school_management_system.invoice.InvoiceAccessPolicy;
import school_management_system.com.school_management_system.invoice.InvoiceCancelledException;
import school_management_system.com.school_management_system.invoice.InvoiceNotFoundException;
import school_management_system.com.school_management_system.invoice.InvoiceRepository;
import school_management_system.com.school_management_system.invoice.InvoiceStatus;

@Service
public class InstallmentServiceImpl implements InstallmentService {

    private final InstallmentRepository installmentRepository;
    private final InvoiceRepository invoiceRepository;
    private final InstallmentSchedule schedule;
    private final CurrentUserProvider currentUserProvider;
    private final Clock clock;

    public InstallmentServiceImpl(
            InstallmentRepository installmentRepository,
            InvoiceRepository invoiceRepository,
            InstallmentSchedule schedule,
            CurrentUserProvider currentUserProvider,
            Clock clock) {
        this.installmentRepository = installmentRepository;
        this.invoiceRepository = invoiceRepository;
        this.schedule = schedule;
        this.currentUserProvider = currentUserProvider;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public InstallmentPlanResponse get(Long invoiceId) {
        Invoice invoice = invoiceRepository.findById(invoiceId)
                .orElseThrow(() -> new InvoiceNotFoundException(invoiceId));
        InvoiceAccessPolicy.assertCanView(currentUserProvider, invoice);
        return toResponse(invoice,
                installmentRepository.findByInvoiceIdAndSupersededAtIsNullOrderBySequenceAsc(invoiceId));
    }

    @Override
    @Transactional
    public InstallmentPlanResponse replace(Long invoiceId, InstallmentPlanRequest request) {
        Invoice invoice = lockOpenInvoice(invoiceId);
        List<InstallmentPlanRequest.Part> parts = request.installments();
        for (int i = 1; i < parts.size(); i++) {
            if (!parts.get(i).dueDate().isAfter(parts.get(i - 1).dueDate())) {
                throw ApiException.badRequest("Each installment must be due after the one before it");
            }
        }
        BigDecimal sum = parts.stream()
                .map(InstallmentPlanRequest.Part::amount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        if (sum.compareTo(invoice.netAmount()) != 0) {
            throw ApiException.badRequest(
                    "The installments add up to " + sum + " but the invoice total is " + invoice.netAmount());
        }

        supersede(invoiceId);
        // The old rows must stop counting as current before new ones take their numbers.
        installmentRepository.flush();
        LocalDateTime now = LocalDateTime.now(clock);
        List<Installment> plan = new ArrayList<>();
        for (int i = 0; i < parts.size(); i++) {
            Installment installment = new Installment();
            installment.setInvoiceId(invoiceId);
            installment.setSequence(i + 1);
            installment.setDueDate(parts.get(i).dueDate());
            installment.setAmount(parts.get(i).amount());
            installment.setCreatedBy(currentUserProvider.getUserIdOrNull());
            installment.setCreatedAt(now);
            plan.add(installment);
        }
        installmentRepository.saveAllAndFlush(plan);
        schedule.refreshDueDate(invoice);
        invoice.recalculateStatus(LocalDate.now(clock));
        return toResponse(invoice, plan);
    }

    /** The invoice keeps the due date it has now. */
    @Override
    @Transactional
    public void remove(Long invoiceId) {
        lockOpenInvoice(invoiceId);
        if (!schedule.hasPlan(invoiceId)) {
            throw ApiException.notFound("This invoice has no installment plan");
        }
        supersede(invoiceId);
    }

    //   ========================= Private Helper Methods ========================

    private Invoice lockOpenInvoice(Long invoiceId) {
        Invoice invoice = invoiceRepository.findByIdForUpdate(invoiceId)
                .orElseThrow(() -> new InvoiceNotFoundException(invoiceId));
        if (invoice.getStatus() == InvoiceStatus.CANCELLED) {
            throw new InvoiceCancelledException(invoiceId);
        }
        return invoice;
    }

    private void supersede(Long invoiceId) {
        LocalDateTime now = LocalDateTime.now(clock);
        installmentRepository.findByInvoiceIdAndSupersededAtIsNullOrderBySequenceAsc(invoiceId)
                .forEach(installment -> installment.setSupersededAt(now));
    }

    private InstallmentPlanResponse toResponse(Invoice invoice, List<Installment> plan) {
        return new InstallmentPlanResponse(invoice.getId(), invoice.netAmount(), invoice.getPaidAmount(),
                plan.isEmpty() ? List.of() : InstallmentSchedule.lines(invoice, plan, LocalDate.now(clock)));
    }
}
