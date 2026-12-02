package school_management_system.com.school_management_system.finance;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import school_management_system.com.school_management_system.common.exception.ApiException;
import school_management_system.com.school_management_system.common.security.CurrentUserProvider;
import school_management_system.com.school_management_system.common.security.StudentAccessPolicy;
import school_management_system.com.school_management_system.invoice.Invoice;
import school_management_system.com.school_management_system.invoice.InvoiceAccessPolicy;
import school_management_system.com.school_management_system.invoice.InvoiceAdjustmentRepository;
import school_management_system.com.school_management_system.invoice.InvoiceNotFoundException;
import school_management_system.com.school_management_system.invoice.InvoiceRepository;
import school_management_system.com.school_management_system.invoice.InvoiceStatus;
import school_management_system.com.school_management_system.invoice.Payment;
import school_management_system.com.school_management_system.invoice.PaymentKind;
import school_management_system.com.school_management_system.invoice.PaymentNotFoundException;
import school_management_system.com.school_management_system.invoice.PaymentRepository;
import school_management_system.com.school_management_system.invoice.ReceiptNumbers;
import school_management_system.com.school_management_system.student.Student;
import school_management_system.com.school_management_system.student.StudentNotFoundException;
import school_management_system.com.school_management_system.student.StudentRepository;

@Service
@Transactional(readOnly = true)
public class StatementServiceImpl implements StatementService {

    private final InvoiceRepository invoiceRepository;
    private final PaymentRepository paymentRepository;
    private final InvoiceAdjustmentRepository adjustmentRepository;
    private final StudentRepository studentRepository;
    private final CurrentUserProvider currentUserProvider;
    private final FinancePdf pdf;
    private final Clock clock;

    public StatementServiceImpl(
            InvoiceRepository invoiceRepository,
            PaymentRepository paymentRepository,
            InvoiceAdjustmentRepository adjustmentRepository,
            StudentRepository studentRepository,
            CurrentUserProvider currentUserProvider,
            FinancePdf pdf,
            Clock clock) {
        this.invoiceRepository = invoiceRepository;
        this.paymentRepository = paymentRepository;
        this.adjustmentRepository = adjustmentRepository;
        this.studentRepository = studentRepository;
        this.currentUserProvider = currentUserProvider;
        this.pdf = pdf;
        this.clock = clock;
    }

    @Override
    public PaymentReceipt getReceipt(Long invoiceId, Long paymentId) {
        Invoice invoice = invoiceRepository.findById(invoiceId)
                .orElseThrow(() -> new InvoiceNotFoundException(invoiceId));
        InvoiceAccessPolicy.assertCanView(currentUserProvider, invoice);
        List<Payment> payments = paymentRepository.findByInvoiceId(invoiceId);
        Payment payment = payments.stream()
                .filter(row -> row.getId().equals(paymentId))
                .findFirst()
                .orElseThrow(() -> new PaymentNotFoundException(paymentId));
        BigDecimal returned = payments.stream()
                .filter(row -> paymentId.equals(row.getReversedPaymentId()))
                .map(Payment::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .negate();
        Student student = invoice.getStudent();
        return new PaymentReceipt(ReceiptNumbers.of(payment), payment.getKind() == PaymentKind.REVERSAL,
                name(student), student.getStudentNumber(), invoiceId, invoice.getDescription(),
                payment.getAmount(), payment.getPaidDate(), payment.getMethod(), payment.getReference(),
                payment.getReason(), returned, invoice.netAmount(), invoice.balance());
    }

    @Override
    public byte[] getReceiptPdf(Long invoiceId, Long paymentId) {
        return pdf.receipt(getReceipt(invoiceId, paymentId));
    }

    @Override
    public Statement getStatement(Long studentId, LocalDate from, LocalDate to) {
        Student student = studentRepository.findById(studentId)
                .orElseThrow(() -> new StudentNotFoundException(studentId));
        StudentAccessPolicy.assertCanView(currentUserProvider, studentId);
        LocalDate end = to != null ? to : LocalDate.now(clock);
        if (from != null && from.isAfter(end)) {
            throw ApiException.badRequest("from must not be after to");
        }

        List<Entry> entries = entries(studentId);
        entries.sort(Comparator.comparing(Entry::date)
                .thenComparing(Entry::type)
                .thenComparing(Entry::sourceId));
        LocalDate start = from != null ? from : entries.isEmpty() ? end : entries.get(0).date();
        BigDecimal balance = BigDecimal.ZERO;
        BigDecimal opening = BigDecimal.ZERO;
        List<Statement.Line> lines = new ArrayList<>();
        for (Entry entry : entries) {
            if (entry.date().isAfter(end)) {
                break;
            }
            balance = balance.add(entry.amount());
            if (entry.date().isBefore(start)) {
                opening = balance;
            } else {
                lines.add(new Statement.Line(entry.date(), entry.type(), entry.invoiceId(), entry.description(),
                        entry.amount(), balance));
            }
        }
        return new Statement(studentId, name(student), student.getStudentNumber(), start, end, opening, lines,
                balance);
    }

    @Override
    public byte[] getStatementPdf(Long studentId, LocalDate from, LocalDate to) {
        return pdf.statement(getStatement(studentId, from, to));
    }

    //   ========================= Private Helper Methods ========================

    private record Entry(LocalDate date, Statement.LineType type, Long sourceId, Long invoiceId,
            String description, BigDecimal amount) {
    }

    private List<Entry> entries(Long studentId) {
        List<Invoice> invoices = invoiceRepository.findByStudentIdOrderByIdAsc(studentId);
        List<Entry> entries = new ArrayList<>();
        if (invoices.isEmpty()) {
            return entries;
        }
        for (Invoice invoice : invoices) {
            LocalDate issued = invoice.getCreatedAt() != null
                    ? invoice.getCreatedAt().toLocalDate() : invoice.getDueDate();
            entries.add(new Entry(issued, Statement.LineType.INVOICE, invoice.getId(), invoice.getId(),
                    invoice.getDescription(), invoice.getAmount()));
            if (invoice.getStatus() == InvoiceStatus.CANCELLED) {
                LocalDate cancelled = invoice.getCancelledAt() != null
                        ? invoice.getCancelledAt().toLocalDate() : issued;
                entries.add(new Entry(cancelled, Statement.LineType.CANCELLATION, invoice.getId(), invoice.getId(),
                        "Cancelled: " + invoice.getDescription(), invoice.netAmount().negate()));
            }
        }
        List<Long> ids = invoices.stream().map(Invoice::getId).toList();
        adjustmentRepository.findByInvoiceIdIn(ids).forEach(adjustment -> entries.add(new Entry(
                adjustment.getCreatedAt().toLocalDate(), Statement.LineType.ADJUSTMENT, adjustment.getId(),
                adjustment.getInvoice().getId(), adjustment.getType() + ": " + adjustment.getReason(),
                adjustment.getAmount())));
        paymentRepository.findByInvoiceIdIn(ids).forEach(payment -> {
            boolean reversal = payment.getKind() == PaymentKind.REVERSAL;
            entries.add(new Entry(payment.getPaidDate(),
                    reversal ? Statement.LineType.REVERSAL : Statement.LineType.PAYMENT, payment.getId(),
                    payment.getInvoice().getId(), ReceiptNumbers.of(payment), payment.getAmount().negate()));
        });
        return entries;
    }

    private static String name(Student student) {
        return student.getFirstName() + " " + student.getLastName();
    }
}
