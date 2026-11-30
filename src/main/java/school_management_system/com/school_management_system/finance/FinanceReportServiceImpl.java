package school_management_system.com.school_management_system.finance;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import school_management_system.com.school_management_system.common.exception.ApiException;
import school_management_system.com.school_management_system.common.export.Csv;
import school_management_system.com.school_management_system.common.response.PageResponse;
import school_management_system.com.school_management_system.common.response.Paging;
import school_management_system.com.school_management_system.installment.Installment;
import school_management_system.com.school_management_system.installment.InstallmentLine;
import school_management_system.com.school_management_system.installment.InstallmentRepository;
import school_management_system.com.school_management_system.installment.InstallmentSchedule;
import school_management_system.com.school_management_system.invoice.AdjustmentType;
import school_management_system.com.school_management_system.invoice.Invoice;
import school_management_system.com.school_management_system.invoice.InvoiceAdjustment;
import school_management_system.com.school_management_system.invoice.InvoiceAdjustmentRepository;
import school_management_system.com.school_management_system.invoice.InvoiceRepository;
import school_management_system.com.school_management_system.invoice.InvoiceStatus;
import school_management_system.com.school_management_system.invoice.Payment;
import school_management_system.com.school_management_system.invoice.PaymentKind;
import school_management_system.com.school_management_system.invoice.PaymentMethod;
import school_management_system.com.school_management_system.invoice.PaymentRepository;
import school_management_system.com.school_management_system.student.Student;

@Service
public class FinanceReportServiceImpl implements FinanceReportService {

    private static final long LONGEST_RANGE_DAYS = 1096;

    private final InvoiceRepository invoiceRepository;
    private final PaymentRepository paymentRepository;
    private final InvoiceAdjustmentRepository adjustmentRepository;
    private final InstallmentRepository installmentRepository;
    private final PaymentReminders reminders;
    private final Clock clock;

    public FinanceReportServiceImpl(
            InvoiceRepository invoiceRepository,
            PaymentRepository paymentRepository,
            InvoiceAdjustmentRepository adjustmentRepository,
            InstallmentRepository installmentRepository,
            PaymentReminders reminders,
            Clock clock) {
        this.invoiceRepository = invoiceRepository;
        this.paymentRepository = paymentRepository;
        this.adjustmentRepository = adjustmentRepository;
        this.installmentRepository = installmentRepository;
        this.reminders = reminders;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public OutstandingReport getOutstanding(int page, int size) {
        Pageable pageable = Paging.of(page, size, Sort.unsorted());
        LocalDate today = LocalDate.now(clock);
        List<OutstandingReport.StudentBalance> students = studentBalances(today);
        AgingBuckets totals = students.stream()
                .map(OutstandingReport.StudentBalance::balance)
                .reduce(AgingBuckets.NONE, AgingBuckets::plus);
        int from = (int) Math.min(pageable.getOffset(), students.size());
        int to = Math.min(from + pageable.getPageSize(), students.size());
        return new OutstandingReport(today, totals, PageResponse.from(
                new PageImpl<>(students.subList(from, to), pageable, students.size())));
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] exportOutstanding() {
        Csv csv = new Csv("Student number", "Student", "Not yet due", "1-30 days", "31-60 days",
                "61-90 days", "Over 90 days", "Total", "Oldest due date");
        studentBalances(LocalDate.now(clock)).forEach(row -> csv.row(row.studentNumber(), row.studentName(),
                row.balance().notYetDue(), row.balance().days1To30(), row.balance().days31To60(),
                row.balance().days61To90(), row.balance().over90Days(), row.balance().total(),
                row.oldestDueDate()));
        return csv.toBytes();
    }

    @Override
    @Transactional(readOnly = true)
    public CollectionReport getCollections(LocalDate from, LocalDate to) {
        List<Payment> payments = payments(from, to);
        BigDecimal received = sum(payments.stream().filter(row -> row.getKind() == PaymentKind.PAYMENT));
        BigDecimal reversed = sum(payments.stream().filter(row -> row.getKind() == PaymentKind.REVERSAL)).negate();
        List<CollectionReport.MethodTotal> byMethod = payments.stream()
                .collect(Collectors.groupingBy(Payment::getMethod, () -> new EnumMap<>(PaymentMethod.class),
                        Collectors.toList()))
                .entrySet().stream()
                .map(entry -> new CollectionReport.MethodTotal(
                        entry.getKey(), sum(entry.getValue().stream()), entry.getValue().size()))
                .toList();
        List<CollectionReport.MonthTotal> byMonth = payments.stream()
                .collect(Collectors.groupingBy(row -> YearMonth.from(row.getPaidDate()), TreeMap::new,
                        Collectors.toList()))
                .entrySet().stream()
                .map(entry -> new CollectionReport.MonthTotal(entry.getKey().toString(),
                        sum(entry.getValue().stream())))
                .toList();
        return new CollectionReport(from, to, received, reversed, received.subtract(reversed), byMethod, byMonth);
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] exportCollections(LocalDate from, LocalDate to) {
        Csv csv = new Csv("Date", "Receipt", "Student", "Invoice", "Method", "Reference", "Amount");
        payments(from, to).stream()
                .map(PaymentRecord::from)
                .forEach(row -> csv.row(row.paidDate(), row.receiptNumber(), row.studentName(), row.invoiceId(),
                        row.method(), row.reference(), row.amount()));
        return csv.toBytes();
    }

    @Override
    @Transactional(readOnly = true)
    public RevenueReport getRevenue(LocalDate from, LocalDate to) {
        assertRange(from, to);
        LocalDateTime start = from.atStartOfDay();
        LocalDateTime end = to.plusDays(1).atStartOfDay().minusNanos(1000);
        BigDecimal billed = invoiceRepository.findByCreatedAtBetween(start, end).stream()
                .filter(invoice -> invoice.getStatus() != InvoiceStatus.CANCELLED)
                .map(Invoice::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        Map<AdjustmentType, BigDecimal> adjustments = adjustmentRepository.findByCreatedAtBetween(start, end)
                .stream()
                .filter(adjustment -> adjustment.getInvoice().getStatus() != InvoiceStatus.CANCELLED)
                .collect(Collectors.toMap(InvoiceAdjustment::getType, InvoiceAdjustment::getAmount,
                        BigDecimal::add, () -> new EnumMap<>(AdjustmentType.class)));
        BigDecimal charges = adjustments.getOrDefault(AdjustmentType.CHARGE, BigDecimal.ZERO);
        BigDecimal netBilled = adjustments.values().stream().reduce(billed, BigDecimal::add);
        return new RevenueReport(from, to, billed, charges,
                reduction(adjustments, AdjustmentType.DISCOUNT),
                reduction(adjustments, AdjustmentType.SCHOLARSHIP),
                reduction(adjustments, AdjustmentType.CREDIT),
                netBilled, sum(payments(from, to).stream()));
    }

    @Override
    @Transactional(readOnly = true)
    public List<PaymentRecord> findByReference(String reference) {
        if (reference == null || reference.isBlank()) {
            throw ApiException.badRequest("reference is required");
        }
        return paymentRepository.findByReferenceIgnoreCaseOrderByIdAsc(reference.trim()).stream()
                .map(PaymentRecord::from)
                .toList();
    }

    @Override
    @Transactional
    public int sendReminders() {
        return reminders.sendDue();
    }

    //   ========================= Private Helper Methods ========================

    private List<OutstandingReport.StudentBalance> studentBalances(LocalDate today) {
        List<Invoice> invoices = invoiceRepository.findOutstanding();
        if (invoices.isEmpty()) {
            return List.of();
        }
        Map<Long, List<Installment>> plans = installmentRepository
                .findByInvoiceIdInAndSupersededAtIsNullOrderBySequenceAsc(
                        invoices.stream().map(Invoice::getId).toList())
                .stream()
                .collect(Collectors.groupingBy(Installment::getInvoiceId));
        Map<Student, List<Invoice>> byStudent = invoices.stream()
                .collect(Collectors.groupingBy(Invoice::getStudent, LinkedHashMap::new, Collectors.toList()));
        return byStudent.entrySet().stream()
                .map(entry -> balanceOf(entry.getKey(), entry.getValue(), plans, today))
                .sorted(Comparator
                        .comparing((OutstandingReport.StudentBalance row) -> row.balance().total())
                        .reversed()
                        .thenComparing(OutstandingReport.StudentBalance::studentId))
                .toList();
    }

    private OutstandingReport.StudentBalance balanceOf(Student student, List<Invoice> invoices,
            Map<Long, List<Installment>> plans, LocalDate today) {
        AgingBuckets balance = AgingBuckets.NONE;
        LocalDate oldest = null;
        for (Invoice invoice : invoices) {
            List<Installment> plan = plans.get(invoice.getId());
            if (plan == null) {
                balance = balance.plus(age(invoice.balance(), invoice.getDueDate(), today));
            } else {
                // Each unpaid part is as late as its own due date.
                for (InstallmentLine line : InstallmentSchedule.lines(invoice, plan, today)) {
                    if (line.remaining().signum() > 0) {
                        balance = balance.plus(age(line.remaining(), line.dueDate(), today));
                    }
                }
            }
            if (oldest == null || invoice.getDueDate().isBefore(oldest)) {
                oldest = invoice.getDueDate();
            }
        }
        return new OutstandingReport.StudentBalance(student.getId(), student.getStudentNumber(),
                student.getFirstName() + " " + student.getLastName(), balance, oldest);
    }

    private static AgingBuckets age(BigDecimal amount, LocalDate dueDate, LocalDate today) {
        return AgingBuckets.of(amount, ChronoUnit.DAYS.between(dueDate, today));
    }

    private List<Payment> payments(LocalDate from, LocalDate to) {
        assertRange(from, to);
        return paymentRepository.findByPaidDateBetweenOrderByPaidDateAscIdAsc(from, to);
    }

    private static void assertRange(LocalDate from, LocalDate to) {
        if (from.isAfter(to)) {
            throw ApiException.badRequest("from must not be after to");
        }
        if (ChronoUnit.DAYS.between(from, to) >= LONGEST_RANGE_DAYS) {
            throw ApiException.badRequest("The range can cover at most three years");
        }
    }

    private static BigDecimal sum(Stream<Payment> payments) {
        return payments.map(Payment::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static BigDecimal reduction(Map<AdjustmentType, BigDecimal> adjustments, AdjustmentType type) {
        return adjustments.getOrDefault(type, BigDecimal.ZERO).negate();
    }
}
