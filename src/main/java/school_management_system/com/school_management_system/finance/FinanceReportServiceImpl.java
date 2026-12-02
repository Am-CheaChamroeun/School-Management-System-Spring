package school_management_system.com.school_management_system.finance;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.EnumMap;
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
import school_management_system.com.school_management_system.invoice.AdjustmentType;
import school_management_system.com.school_management_system.invoice.Payment;
import school_management_system.com.school_management_system.invoice.PaymentKind;
import school_management_system.com.school_management_system.invoice.PaymentMethod;
import school_management_system.com.school_management_system.invoice.PaymentRepository;

@Service
public class FinanceReportServiceImpl implements FinanceReportService {

    private static final long LONGEST_RANGE_DAYS = 1096;

    private final FinanceQueries queries;
    private final PaymentRepository paymentRepository;
    private final PaymentReminders reminders;
    private final Clock clock;

    public FinanceReportServiceImpl(
            FinanceQueries queries,
            PaymentRepository paymentRepository,
            PaymentReminders reminders,
            Clock clock) {
        this.queries = queries;
        this.paymentRepository = paymentRepository;
        this.reminders = reminders;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public OutstandingReport getOutstanding(int page, int size) {
        Pageable pageable = Paging.of(page, size, Sort.unsorted());
        LocalDate today = LocalDate.now(clock);
        FinanceQueries.Outstanding found =
                queries.outstanding(today, pageable.getOffset(), pageable.getPageSize());
        return new OutstandingReport(today, found.totals(), PageResponse.from(
                new PageImpl<>(found.rows(), pageable, found.students())));
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] exportOutstanding() {
        Csv csv = new Csv("Student number", "Student", "Not yet due", "1-30 days", "31-60 days",
                "61-90 days", "Over 90 days", "Total", "Oldest due date");
        // A download holds every student by design, so it has no page limit.
        queries.outstanding(LocalDate.now(clock), 0, Long.MAX_VALUE).rows()
                .forEach(row -> csv.row(row.studentNumber(), row.studentName(),
                        row.balance().notYetDue(), row.balance().days1To30(), row.balance().days31To60(),
                        row.balance().days61To90(), row.balance().over90Days(), row.balance().total(),
                        row.oldestDueDate()));
        return csv.toBytes();
    }

    @Override
    @Transactional(readOnly = true)
    public CollectionReport getCollections(LocalDate from, LocalDate to) {
        assertRange(from, to);
        List<FinanceQueries.Collected> rows = queries.collections(from, to);
        BigDecimal received = sum(rows.stream().filter(row -> row.kind() == PaymentKind.PAYMENT));
        BigDecimal reversed = sum(rows.stream().filter(row -> row.kind() == PaymentKind.REVERSAL)).negate();
        List<CollectionReport.MethodTotal> byMethod = rows.stream()
                .collect(Collectors.groupingBy(FinanceQueries.Collected::method,
                        () -> new EnumMap<>(PaymentMethod.class), Collectors.toList()))
                .entrySet().stream()
                .map(entry -> new CollectionReport.MethodTotal(entry.getKey(), sum(entry.getValue().stream()),
                        entry.getValue().stream().mapToLong(FinanceQueries.Collected::transactions).sum()))
                .toList();
        List<CollectionReport.MonthTotal> byMonth = rows.stream()
                .collect(Collectors.groupingBy(FinanceQueries.Collected::month, TreeMap::new,
                        Collectors.toList()))
                .entrySet().stream()
                .map(entry -> new CollectionReport.MonthTotal(entry.getKey(), sum(entry.getValue().stream())))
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
        Map<String, BigDecimal> totals = queries.revenue(from, to);
        BigDecimal billed = totals.get("BILLED");
        BigDecimal netBilled = Stream.of(AdjustmentType.values())
                .map(type -> adjustment(totals, type))
                .reduce(billed, BigDecimal::add);
        return new RevenueReport(from, to, billed, adjustment(totals, AdjustmentType.CHARGE),
                adjustment(totals, AdjustmentType.DISCOUNT).negate(),
                adjustment(totals, AdjustmentType.SCHOLARSHIP).negate(),
                adjustment(totals, AdjustmentType.CREDIT).negate(),
                netBilled, totals.get("COLLECTED"));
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

    private static BigDecimal sum(Stream<FinanceQueries.Collected> rows) {
        return rows.map(FinanceQueries.Collected::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static BigDecimal adjustment(Map<String, BigDecimal> totals, AdjustmentType type) {
        return totals.getOrDefault(type.name(), BigDecimal.ZERO);
    }
}
