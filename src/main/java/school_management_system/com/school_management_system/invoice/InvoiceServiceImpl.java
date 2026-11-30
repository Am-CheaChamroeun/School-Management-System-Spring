package school_management_system.com.school_management_system.invoice;

import school_management_system.com.school_management_system.installment.InstallmentSchedule;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import school_management_system.com.school_management_system.common.exception.ApiException;
import school_management_system.com.school_management_system.common.response.PageResponse;
import school_management_system.com.school_management_system.common.response.Paging;
import school_management_system.com.school_management_system.common.security.CurrentUserProvider;
import school_management_system.com.school_management_system.student.Student;
import school_management_system.com.school_management_system.student.StudentNotFoundException;
import school_management_system.com.school_management_system.student.StudentRepository;

@Service
public class InvoiceServiceImpl implements InvoiceService {

    private final InvoiceRepository invoiceRepository;
    private final StudentRepository studentRepository;
    private final PaymentRepository paymentRepository;
    private final InvoiceAdjustmentRepository adjustmentRepository;
    private final CurrentUserProvider currentUserProvider;
    private final Clock clock;
    private final InstallmentSchedule installmentSchedule;

    public InvoiceServiceImpl(
            InvoiceRepository invoiceRepository,
            StudentRepository studentRepository,
            PaymentRepository paymentRepository,
            InvoiceAdjustmentRepository adjustmentRepository,
            CurrentUserProvider currentUserProvider,
            Clock clock,
            InstallmentSchedule installmentSchedule) {
        this.invoiceRepository = invoiceRepository;
        this.studentRepository = studentRepository;
        this.paymentRepository = paymentRepository;
        this.adjustmentRepository = adjustmentRepository;
        this.currentUserProvider = currentUserProvider;
        this.clock = clock;
        this.installmentSchedule = installmentSchedule;
    }

    @Override
    @Transactional
    public InvoiceResponse create(InvoiceRequest request) {
        Invoice invoice = new Invoice();
        invoice.setStudent(findStudent(request.getStudentId()));
        invoice.setDescription(request.getDescription());
        invoice.setAmount(request.getAmount());
        invoice.setDueDate(request.getDueDate());
        invoice.setStatus(InvoiceStatus.UNPAID);

        Invoice saved = invoiceRepository.save(invoice);
        return InvoiceResponse.from(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public InvoiceResponse getById(Long id) {
        return InvoiceResponse.from(findViewable(id));
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<InvoiceResponse> getAll(int page, int size) {
        Pageable pageable = Paging.of(page, size, Sort.by("id"));
        Page<Invoice> invoicePage;
        if (currentUserProvider.isStudent()) {
            invoicePage = invoiceRepository.findByStudentId(currentUserProvider.getOwnStudentId(), pageable);
        } else if (currentUserProvider.isParent()) {
            invoicePage = invoiceRepository.findByStudentIdIn(currentUserProvider.getOwnStudentIds(), pageable);
        } else {
            invoicePage = invoiceRepository.findAll(pageable);
        }
        return PageResponse.from(invoicePage.map(InvoiceResponse::from));
    }

    /**
     * Once money has been recorded against an invoice, who owes it and the
     * original amount are history. Corrections go through adjustments.
     */
    @Override
    @Transactional
    public InvoiceResponse update(Long id, InvoiceRequest request) {
        Invoice invoice = lockInvoice(id);
        if (invoice.getStatus() == InvoiceStatus.CANCELLED) {
            throw new InvoiceCancelledException(id);
        }

        if (hasFinancialHistory(id)) {
            boolean studentChanges = !invoice.getStudent().getId().equals(request.getStudentId());
            boolean amountChanges = invoice.getAmount().compareTo(request.getAmount()) != 0;
            if (studentChanges || amountChanges) {
                throw ApiException.conflict("The student and amount cannot change once payments or adjustments "
                        + "exist. Record an adjustment or reverse the payments instead.");
            }
        }
        boolean dueDateChanges = !request.getDueDate().equals(invoice.getDueDate());
        if ((dueDateChanges || invoice.getAmount().compareTo(request.getAmount()) != 0)
                && installmentSchedule.hasPlan(id)) {
            throw ApiException.conflict("This invoice has an installment plan; change or remove the plan first");
        }

        invoice.setStudent(findStudent(request.getStudentId()));
        invoice.setDescription(request.getDescription());
        invoice.setAmount(request.getAmount());
        invoice.setDueDate(request.getDueDate());
        if (dueDateChanges) {
            // A new due date deserves a new reminder if it is missed again.
            invoice.setOverdueNotifiedAt(null);
            invoice.recalculateStatus(LocalDate.now(clock));
        }

        Invoice saved = invoiceRepository.save(invoice);
        return InvoiceResponse.from(saved);
    }

    @Override
    @Transactional
    public InvoiceResponse cancel(Long id, CancelInvoiceRequest request) {
        Invoice invoice = lockInvoice(id);
        if (invoice.getStatus() == InvoiceStatus.CANCELLED) {
            throw new InvoiceCancelledException(id);
        }
        if (invoice.getPaidAmount().signum() != 0) {
            throw ApiException.conflict("Reverse the recorded payments before cancelling this invoice");
        }
        invoice.setStatus(InvoiceStatus.CANCELLED);
        invoice.setCancelledAt(LocalDateTime.now(clock));
        invoice.setCancelledBy(currentUserProvider.getUserIdOrNull());
        invoice.setCancellationReason(request.getReason());
        return InvoiceResponse.from(invoiceRepository.save(invoice));
    }

    @Override
    @Transactional
    public AdjustmentResponse addAdjustment(Long id, AdjustmentRequest request) {
        Invoice invoice = lockInvoice(id);
        BigDecimal signed = request.getType().increasesAmountDue()
                ? request.getAmount()
                : request.getAmount().negate();
        String key = IdempotencyKeys.normalise(request.getIdempotencyKey());

        Optional<InvoiceAdjustment> replay =
                key == null ? Optional.empty() : adjustmentRepository.findByIdempotencyKey(key);
        if (replay.isPresent()) {
            InvoiceAdjustment earlier = replay.get();
            if (!earlier.getInvoice().getId().equals(id) || earlier.getType() != request.getType()
                    || earlier.getAmount().compareTo(signed) != 0) {
                throw IdempotencyKeys.reused();
            }
            return AdjustmentResponse.from(earlier, invoice);
        }

        if (invoice.getStatus() == InvoiceStatus.CANCELLED) {
            throw new InvoiceCancelledException(id);
        }
        BigDecimal newNet = invoice.netAmount().add(signed);
        if (newNet.signum() < 0) {
            throw ApiException.conflict("An adjustment cannot make the invoice total negative");
        }
        if (newNet.compareTo(invoice.getPaidAmount()) < 0) {
            throw ApiException.conflict("The new total " + newNet + " would be less than the " + invoice.getPaidAmount()
                    + " already paid. Reverse a payment first.");
        }

        InvoiceAdjustment adjustment = new InvoiceAdjustment();
        adjustment.setInvoice(invoice);
        adjustment.setType(request.getType());
        adjustment.setAmount(signed);
        adjustment.setReason(request.getReason());
        adjustment.setIdempotencyKey(key);
        adjustment.setCreatedBy(currentUserProvider.getUserIdOrNull());
        InvoiceAdjustment saved = adjustmentRepository.save(adjustment);

        invoice.setAdjustmentAmount(invoice.getAdjustmentAmount().add(signed));
        installmentSchedule.refreshDueDate(invoice);
        invoice.recalculateStatus(LocalDate.now(clock));
        invoiceRepository.save(invoice);
        return AdjustmentResponse.from(saved, invoice);
    }

    @Override
    @Transactional(readOnly = true)
    public List<AdjustmentResponse> getAdjustments(Long id) {
        Invoice invoice = findViewable(id);
        return adjustmentRepository.findByInvoiceIdOrderByIdAsc(id).stream()
                .map(adjustment -> AdjustmentResponse.from(adjustment, invoice))
                .toList();
    }

    @Override
    @Transactional
    public void delete(Long id) {
        if (!invoiceRepository.existsById(id)) {
            throw new InvoiceNotFoundException(id);
        }
        if (hasFinancialHistory(id)) {
            throw new InvoiceHasPaymentsException(id);
        }
        invoiceRepository.deleteById(id);
    }

    //   ========================= Private Helper Methods ========================

    private Invoice findViewable(Long id) {
        Invoice invoice = invoiceRepository.findById(id)
                .orElseThrow(() -> new InvoiceNotFoundException(id));
        InvoiceAccessPolicy.assertCanView(currentUserProvider, invoice);
        return invoice;
    }

    private Invoice lockInvoice(Long id) {
        return invoiceRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new InvoiceNotFoundException(id));
    }

    private boolean hasFinancialHistory(Long invoiceId) {
        return paymentRepository.existsByInvoiceId(invoiceId) || adjustmentRepository.existsByInvoiceId(invoiceId);
    }

    private Student findStudent(Long studentId) {
        return studentRepository.findById(studentId)
                .orElseThrow(() -> new StudentNotFoundException(studentId));
    }
}
