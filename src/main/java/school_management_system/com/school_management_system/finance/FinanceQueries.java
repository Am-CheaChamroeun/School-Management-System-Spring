package school_management_system.com.school_management_system.finance;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import school_management_system.com.school_management_system.invoice.PaymentKind;
import school_management_system.com.school_management_system.invoice.PaymentMethod;

/** The finance reports, added up by the database. Each method is one read-only statement. */
@Repository
class FinanceQueries {

    /**
     * Unpaid money per student, split by how late it is. It must give the same
     * answer as {@code InstallmentSchedule.lines}: charges made after a plan was
     * agreed go on its last installment, reductions come off the end, and money
     * paid fills the oldest installment first.
     */
    private static final String STUDENT_BALANCES = """
            with unpaid as (
                select id, student_id, due_date, amount + adjustment_amount as net, paid_amount
                from invoices
                where status <> 'CANCELLED' and amount + adjustment_amount > paid_amount
            ),
            planned as (
                select u.id as invoice_id, u.net, u.paid_amount, n.sequence, n.due_date, n.amount,
                       coalesce(sum(n.amount) over earlier, 0) as planned_before,
                       n.sequence = max(n.sequence) over (partition by u.id) as is_last
                from unpaid u
                join installments n on n.invoice_id = u.id and n.superseded_at is null
                window earlier as (partition by u.id order by n.sequence
                                   rows between unbounded preceding and 1 preceding)
            ),
            adjusted as (
                select invoice_id, paid_amount, sequence, due_date,
                       greatest(case when is_last then net - planned_before
                                     else least(amount, net - planned_before) end, 0) as amount
                from planned
            ),
            allocated as (
                select invoice_id, due_date, amount, paid_amount,
                       coalesce(sum(amount) over (partition by invoice_id order by sequence
                               rows between unbounded preceding and 1 preceding), 0) as filled_before
                from adjusted
            ),
            parts as (
                select invoice_id, due_date,
                       amount - greatest(least(amount, paid_amount - filled_before), 0) as remaining
                from allocated
                union all
                select u.id, u.due_date, u.net - u.paid_amount
                from unpaid u
                where not exists (select 1 from installments n
                                  where n.invoice_id = u.id and n.superseded_at is null)
            ),
            aged as (
                select u.student_id, u.due_date as invoice_due_date, p.remaining,
                       cast(:today as date) - p.due_date as days_late
                from parts p
                join unpaid u on u.id = p.invoice_id
                where p.remaining > 0
            ),
            per_student as (
                select student_id,
                       coalesce(sum(remaining) filter (where days_late <= 0), 0) as not_yet_due,
                       coalesce(sum(remaining) filter (where days_late between 1 and 30), 0) as days_1_30,
                       coalesce(sum(remaining) filter (where days_late between 31 and 60), 0) as days_31_60,
                       coalesce(sum(remaining) filter (where days_late between 61 and 90), 0) as days_61_90,
                       coalesce(sum(remaining) filter (where days_late > 90), 0) as over_90,
                       sum(remaining) as total,
                       min(invoice_due_date) as oldest_due_date
                from aged
                group by student_id
            )
            """;

    /** The school-wide totals and one page of students, from the same snapshot of the data. */
    private static final String OUTSTANDING_PAGE = STUDENT_BALANCES + """
            , totals as (
                select count(*) as students,
                       coalesce(sum(not_yet_due), 0) as all_not_yet_due,
                       coalesce(sum(days_1_30), 0) as all_days_1_30,
                       coalesce(sum(days_31_60), 0) as all_days_31_60,
                       coalesce(sum(days_61_90), 0) as all_days_61_90,
                       coalesce(sum(over_90), 0) as all_over_90,
                       coalesce(sum(total), 0) as all_total
                from per_student
            ),
            page as (
                select b.*, s.student_number, s.first_name || ' ' || s.last_name as student_name
                from per_student b
                join students s on s.id = b.student_id
                order by b.total desc, b.student_id
                limit :limit offset :offset
            )
            select t.*, p.*
            from totals t
            left join page p on true
            order by p.total desc, p.student_id
            """;

    private final NamedParameterJdbcTemplate jdbc;

    FinanceQueries(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    record Outstanding(long students, AgingBuckets totals, List<OutstandingReport.StudentBalance> rows) {
    }

    Outstanding outstanding(LocalDate today, long offset, long limit) {
        return jdbc.query(OUTSTANDING_PAGE,
                Map.of("today", today, "offset", offset, "limit", limit),
                results -> {
                    long students = 0;
                    AgingBuckets totals = AgingBuckets.NONE;
                    List<OutstandingReport.StudentBalance> rows = new ArrayList<>();
                    while (results.next()) {
                        students = results.getLong("students");
                        totals = new AgingBuckets(results.getBigDecimal("all_not_yet_due"),
                                results.getBigDecimal("all_days_1_30"), results.getBigDecimal("all_days_31_60"),
                                results.getBigDecimal("all_days_61_90"), results.getBigDecimal("all_over_90"),
                                results.getBigDecimal("all_total"));
                        long studentId = results.getLong("student_id");
                        if (results.wasNull()) {
                            continue; // A page past the end still reports the totals.
                        }
                        rows.add(new OutstandingReport.StudentBalance(studentId,
                                results.getString("student_number"), results.getString("student_name"),
                                new AgingBuckets(results.getBigDecimal("not_yet_due"),
                                        results.getBigDecimal("days_1_30"), results.getBigDecimal("days_31_60"),
                                        results.getBigDecimal("days_61_90"), results.getBigDecimal("over_90"),
                                        results.getBigDecimal("total")),
                                results.getObject("oldest_due_date", LocalDate.class)));
                    }
                    return new Outstanding(students, totals, rows);
                });
    }

    /** One row per method, month and kind that had any money. */
    record Collected(PaymentMethod method, String month, PaymentKind kind, BigDecimal amount, long transactions) {
    }

    List<Collected> collections(LocalDate from, LocalDate to) {
        return jdbc.query("""
                select method, to_char(paid_date, 'YYYY-MM') as month, kind,
                       sum(amount) as amount, count(*) as transactions
                from payments
                where paid_date between :from and :to
                group by method, month, kind
                order by month, method, kind
                """, Map.of("from", from, "to", to),
                (row, index) -> new Collected(PaymentMethod.valueOf(row.getString("method")),
                        row.getString("month"), PaymentKind.valueOf(row.getString("kind")),
                        row.getBigDecimal("amount"), row.getLong("transactions")));
    }

    /**
     * Totals keyed BILLED, COLLECTED and by adjustment type (only the types that
     * occurred). Billing and adjustments count on the day they were recorded.
     */
    Map<String, BigDecimal> revenue(LocalDate from, LocalDate to) {
        Map<String, BigDecimal> totals = new HashMap<>();
        jdbc.query("""
                select 'BILLED' as line, coalesce(sum(amount), 0) as amount
                from invoices
                where created_at >= :start and created_at < :end and status <> 'CANCELLED'
                union all
                select a.type, sum(a.amount)
                from invoice_adjustments a
                join invoices i on i.id = a.invoice_id
                where a.created_at >= :start and a.created_at < :end and i.status <> 'CANCELLED'
                group by a.type
                union all
                select 'COLLECTED', coalesce(sum(amount), 0)
                from payments
                where paid_date between :from and :to
                """,
                Map.of("from", from, "to", to,
                        "start", from.atStartOfDay(), "end", to.plusDays(1).atStartOfDay()),
                row -> {
                    totals.put(row.getString("line"), row.getBigDecimal("amount"));
                });
        return totals;
    }
}
