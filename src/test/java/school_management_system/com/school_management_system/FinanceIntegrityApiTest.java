package school_management_system.com.school_management_system;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import school_management_system.com.school_management_system.invoice.FeeInvoiceGenerationScheduler;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.beans.factory.annotation.Autowired;

import school_management_system.com.school_management_system.support.ApiClient;
import school_management_system.com.school_management_system.support.ApiTestBase;

/** Regression tests for audit findings C4, C5, H1, M6, M8 and M10, against a real database. */
class FinanceIntegrityApiTest extends ApiTestBase {

    private Map<String, Object> payment(String amount) {
        return Map.of("amount", amount, "paidDate", LocalDate.now().toString(), "method", "CASH");
    }

    private BigDecimal money(long invoice, String field) {
        return admin.get("/api/invoices/" + invoice).expect(200).body().get(field).decimalValue();
    }

    private String status(long invoice) {
        return admin.get("/api/invoices/" + invoice).expect(200).body().get("status").asString();
    }

    @Test
    void c4_parallelPaymentsNeverOverpayAnInvoice() {
        long invoice = newInvoice(newStudent(null).id(), "100.00");

        List<ApiClient.Response> responses = inParallel(8,
                i -> admin.post("/api/invoices/" + invoice + "/payments", payment("100.00")));

        assertThat(responses).filteredOn(r -> r.status() / 100 == 2).hasSize(1);
        assertThat(responses).filteredOn(r -> r.status() >= 500).isEmpty();
        assertThat(money(invoice, "paidAmount")).isEqualByComparingTo("100.00");
        assertThat(status(invoice)).isEqualTo("PAID");
    }

    @Test
    void c4_parallelRetriesWithOneIdempotencyKeyRecordOnePayment() {
        long invoice = newInvoice(newStudent(null).id(), "100.00");
        String key = unique("pay");

        List<ApiClient.Response> responses = inParallel(8, i -> admin.post(
                "/api/invoices/" + invoice + "/payments", payment("10.00"), Map.of("Idempotency-Key", key)));

        assertThat(responses).allMatch(r -> r.status() / 100 == 2);
        assertThat(responses.stream().map(r -> r.body().get("id").asLong()).distinct()).hasSize(1);
        assertThat(money(invoice, "paidAmount")).isEqualByComparingTo("10.00");

        admin.post("/api/invoices/" + invoice + "/payments", payment("11.00"), Map.of("Idempotency-Key", key))
                .expect(409);
    }

    @Test
    void c5_paidInvoiceKeepsItsStudentAndAmount() {
        long owner = newStudent(null).id();
        long other = newStudent(null).id();
        long invoice = newInvoice(owner, "100.00");
        admin.post("/api/invoices/" + invoice + "/payments", payment("60.00")).ok();
        String due = LocalDate.now().plusDays(30).toString();

        admin.put("/api/invoices/" + invoice,
                Map.of("studentId", owner, "description", "Fee", "amount", "10.00", "dueDate", due)).expect(409);
        admin.put("/api/invoices/" + invoice,
                Map.of("studentId", other, "description", "Fee", "amount", "100.00", "dueDate", due)).expect(409);
        admin.delete("/api/invoices/" + invoice).expect(409);

        assertThat(money(invoice, "amount")).isEqualByComparingTo("100.00");
        assertThat(admin.get("/api/invoices/" + invoice).body().get("student").get("id").asLong()).isEqualTo(owner);
    }

    @Test
    void c5_mistakesAreCorrectedByReversalWithoutErasingHistory() {
        long invoice = newInvoice(newStudent(null).id(), "100.00");
        String payments = "/api/invoices/" + invoice + "/payments";
        long paymentId = admin.post(payments, payment("100.00")).id();

        List<ApiClient.Response> reversals = inParallel(5, i -> admin.post(
                payments + "/" + paymentId + "/reverse", Map.of("reason", "Entered twice")));

        assertThat(reversals).filteredOn(r -> r.status() / 100 == 2).hasSize(1);
        assertThat(reversals).filteredOn(r -> r.status() == 409).hasSize(4);
        assertThat(admin.get(payments).body().size()).isEqualTo(2);
        assertThat(money(invoice, "paidAmount")).isEqualByComparingTo("0");
        assertThat(money(invoice, "balance")).isEqualByComparingTo("100.00");
        assertThat(status(invoice)).isEqualTo("UNPAID");
    }

    @Test
    void h1_teachersCannotReadAnyFinancialData() {
        Person student = newStudent(null);
        long invoice = newInvoice(student.id(), "100.00");
        ApiClient teacher = newTeacher().api();

        teacher.get("/api/invoices").expect(403);
        teacher.get("/api/invoices/" + invoice).expect(403);
        teacher.get("/api/invoices/" + invoice + "/payments").expect(403);
        teacher.get("/api/invoices/" + invoice + "/adjustments").expect(403);

        student.api().get("/api/invoices/" + invoice).expect(200);
        newGuardian(student.id()).api().get("/api/invoices/" + invoice).expect(200);
        newStudent(null).api().get("/api/invoices/" + invoice).expect(403);
        newGuardian().api().get("/api/invoices/" + invoice + "/payments").expect(403);
    }

    @Test
    void m6_paymentDatesAndPrecisionAreValidated() {
        long invoice = newInvoice(newStudent(null).id(), "100.00");
        String payments = "/api/invoices/" + invoice + "/payments";

        admin.post(payments, Map.of("amount", "10.00",
                "paidDate", LocalDate.now().plusDays(400).toString(), "method", "CASH")).expect(400);
        admin.post(payments, payment("10.005")).expect(400);
        admin.post(payments, payment("0")).expect(400);

        assertThat(money(invoice, "paidAmount")).isEqualByComparingTo("0");
    }

    @Test
    void m8_partPaymentOfAnOverdueInvoiceLeavesItOverdue() {
        long student = newStudent(null).id();
        long invoice = admin.post("/api/invoices", Map.of("studentId", student, "description", "Late fee",
                "amount", "100.00", "dueDate", LocalDate.now().minusDays(1).toString())).id();

        admin.post("/api/invoices/" + invoice + "/payments", payment("10.00")).ok();

        assertThat(status(invoice)).isEqualTo("OVERDUE");
    }

    @Test
    void m10_cancellingKeepsTheInvoiceAndStopsPayments() {
        long invoice = newInvoice(newStudent(null).id(), "100.00");

        admin.patch("/api/invoices/" + invoice + "/cancel", Map.of("reason", "Raised in error")).expect(200);

        assertThat(status(invoice)).isEqualTo("CANCELLED");
        admin.post("/api/invoices/" + invoice + "/payments", payment("10.00")).expect(409);
        admin.patch("/api/invoices/" + invoice + "/cancel", Map.of("reason", "Again")).expect(409);
    }

    @Autowired
    private FeeInvoiceGenerationScheduler feeInvoiceGeneration;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void m9_parallelFeeGenerationBillsEachStudentOnce() {
        long term = newTerm();
        long classRoom = newClassRoom(12, 30, null);
        for (int i = 0; i < 5; i++) {
            newStudent(classRoom);
        }
        long feeStructure = admin.post("/api/fee-structures", java.util.Map.of(
                "gradeLevel", 12, "termId", term, "description", unique("Tuition"), "amount", "250.00")).id();
        admin.patch("/api/terms/" + term + "/activate", null).expect(200);

        inParallel(6, i -> {
            feeInvoiceGeneration.generateInvoicesForCurrentTerm();
            return null;
        });

        var counts = jdbc.queryForMap(
                "select count(*) as invoices, count(distinct student_id) as students "
                        + "from invoices where fee_structure_id = ?", feeStructure);
        org.assertj.core.api.Assertions.assertThat((Long) counts.get("students")).isGreaterThanOrEqualTo(5L);
        org.assertj.core.api.Assertions.assertThat(counts.get("invoices")).isEqualTo(counts.get("students"));
    }
}
