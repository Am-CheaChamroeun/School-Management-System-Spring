package school_management_system.com.school_management_system;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import school_management_system.com.school_management_system.support.ApiClient;
import school_management_system.com.school_management_system.support.ApiTestBase;
import tools.jackson.databind.JsonNode;

class FinanceFeatureApiTest extends ApiTestBase {

    private final LocalDate today = LocalDate.now();

    @Test
    void anAwardReducesAnInvoiceOnceEvenWhenAppliedInParallel() {
        long student = newStudent(null).id();
        long invoice = newInvoice(student, "200.00");
        long half = scholarship("SCHOLARSHIP", "PERCENT", "50");
        long fixed = scholarship("DISCOUNT", "FIXED", "150.00");
        award(student, half).ok();
        award(student, half).expect(409);
        award(student, fixed).ok();

        List<ApiClient.Response> responses = inParallel(6,
                i -> admin.post("/api/invoices/" + invoice + "/apply-scholarships", Map.of()));

        assertThat(responses).allMatch(response -> response.status() == 200);
        // 50% first, then the fixed amount only as far as the balance goes.
        assertThat(money(invoice, "adjustmentAmount")).isEqualByComparingTo("-200.00");
        assertThat(money(invoice, "balance")).isEqualByComparingTo("0");
        assertThat(admin.get("/api/invoices/" + invoice + "/adjustments").ok().body()).hasSize(2);
    }

    @Test
    void aReductionNeverGoesBelowWhatIsPaidAndARevokedAwardDoesNothing() {
        long student = newStudent(null).id();
        long invoice = newInvoice(student, "100.00");
        pay(invoice, "80.00").ok();
        long award = award(student, scholarship("SCHOLARSHIP", "PERCENT", "50")).id();

        admin.post("/api/invoices/" + invoice + "/apply-scholarships", Map.of()).ok();
        assertThat(money(invoice, "adjustmentAmount")).isEqualByComparingTo("-20.00");

        admin.patch("/api/students/" + student + "/scholarships/" + award + "/revoke",
                Map.of("reason", "Left the programme")).ok();
        long next = newInvoice(student, "100.00");
        assertThat(admin.post("/api/invoices/" + next + "/apply-scholarships", Map.of()).ok().body()).isEmpty();
    }

    @Test
    void theInvoiceDueDateFollowsTheInstallmentPlan() {
        Person student = newStudent(null);
        long invoice = newInvoice(student.id(), "90.00");
        String path = "/api/invoices/" + invoice + "/installments";

        admin.put(path, plan(today.plusDays(10), "30.00", today.plusDays(40), "50.00")).expect(400);
        admin.put(path, plan(today.plusDays(40), "40.00", today.plusDays(10), "50.00")).expect(400);
        newTeacher().api().get(path).expect(403);
        student.api().put(path, plan(today.plusDays(10), "40.00", today.plusDays(40), "50.00")).expect(403);
        admin.put(path, plan(today.minusDays(5), "40.00", today.plusDays(40), "50.00")).ok();
        assertThat(field(invoice, "status")).isEqualTo("OVERDUE");

        long payment = pay(invoice, "40.00").id();
        assertThat(field(invoice, "dueDate")).isEqualTo(today.plusDays(40).toString());
        assertThat(field(invoice, "status")).isEqualTo("PARTIALLY_PAID");
        JsonNode lines = student.api().get(path).ok().body().get("installments");
        assertThat(lines.get(0).get("status").asString()).isEqualTo("PAID");
        assertThat(lines.get(1).get("status").asString()).isEqualTo("DUE");
        admin.put("/api/invoices/" + invoice, Map.of("studentId", student.id(), "description", "Fee",
                "amount", "90.00", "dueDate", today.plusDays(90).toString())).expect(409);

        admin.post("/api/invoices/" + invoice + "/payments/" + payment + "/reverse",
                Map.of("reason", "Wrong student")).ok();
        assertThat(field(invoice, "status")).isEqualTo("OVERDUE");
        // Replacing the plan keeps working after the old one is retired.
        admin.put(path, plan(today.plusDays(5), "45.00", today.plusDays(35), "45.00")).ok();
        assertThat(field(invoice, "status")).isEqualTo("UNPAID");
        admin.delete(path).ok();
        assertThat(admin.get(path).ok().body().get("installments")).isEmpty();
    }

    @Test
    void receiptsAndStatementsAreForTheFamilyAndAdministratorsOnly() {
        Person teacher = newTeacher();
        Person student = newStudent(newClassRoom(8, 30, teacher.id()));
        Person parent = newGuardian(student.id());
        Person other = newStudent(null);
        long invoice = newInvoice(student.id(), "100.00");
        long cancelled = newInvoice(student.id(), "25.00");
        admin.patch("/api/invoices/" + cancelled + "/cancel", Map.of("reason", "Raised twice")).ok();
        long payment = pay(invoice, "60.00").id();
        admin.post("/api/invoices/" + invoice + "/payments/" + payment + "/reverse",
                Map.of("reason", "Partly refunded", "amount", "10.00")).ok();

        String receipt = "/api/invoices/" + invoice + "/payments/" + payment + "/receipt";
        ApiClient.Response pdf = parent.api().get(receipt).expect(200);
        assertThat(pdf.header("Content-Type")).startsWith("application/pdf");
        assertThat(pdf.text()).startsWith("%PDF");
        // Asking for JSON from a PDF endpoint is the caller's mistake: 406, never a 500.
        parent.api().get(receipt, Map.of("Accept", "application/json")).expect(406);
        other.api().get(receipt).expect(403);
        teacher.api().get(receipt).expect(403);
        admin.get("/api/invoices/" + cancelled + "/payments/" + payment + "/receipt").expect(404);

        String statement = "/api/students/" + student.id() + "/statement";
        JsonNode account = student.api().get(statement).ok().body();
        assertThat(account.get("closingBalance").decimalValue()).isEqualByComparingTo("50.00");
        assertThat(account.get("lines")).hasSize(5);
        JsonNode later = parent.api().get(statement + "?from=" + today.plusDays(1) + "&to=" + today.plusDays(2))
                .ok().body();
        assertThat(later.get("openingBalance").decimalValue()).isEqualByComparingTo("50.00");
        assertThat(later.get("lines")).isEmpty();
        assertThat(parent.api().get(statement + "/pdf").expect(200).text()).startsWith("%PDF");
        other.api().get(statement).expect(403);
        teacher.api().get(statement).expect(403);
    }

    @Test
    void reportsAddUpAndAreForAdministrators() {
        Person student = newStudent(null);
        long invoice = admin.post("/api/invoices", Map.of("studentId", student.id(),
                "description", "=HYPERLINK(1)", "amount", "999999.00",
                "dueDate", today.minusDays(45).toString())).id();
        String reference = unique("SLIP");
        admin.post("/api/invoices/" + invoice + "/payments", Map.of("amount", "999.00",
                "paidDate", today.toString(), "method", "BANK_TRANSFER", "reference", reference)).ok();

        JsonNode outstanding = admin.get("/api/finance/outstanding?size=100").ok().body();
        JsonNode row = null;
        for (JsonNode item : outstanding.get("students").get("data")) {
            if (item.get("studentId").asLong() == student.id()) {
                row = item;
            }
        }
        assertThat(row).as("the largest balance is listed first").isNotNull();
        assertThat(row.get("balance").get("days31To60").decimalValue()).isEqualByComparingTo("999000.00");

        JsonNode found = admin.get("/api/finance/payments?reference=" + reference.toLowerCase()).ok().body();
        assertThat(found).hasSize(1);
        String range = "?from=" + today + "&to=" + today;
        JsonNode collections = admin.get("/api/finance/collections" + range).ok().body();
        assertThat(collections.get("net").decimalValue()).isEqualByComparingTo(
                collections.get("received").decimalValue().subtract(collections.get("reversed").decimalValue()));
        assertThat(admin.get("/api/finance/collections/export" + range).expect(200).text()).contains(reference);
        assertThat(admin.get("/api/finance/outstanding/export").expect(200).text())
                .startsWith("﻿Student number");
        JsonNode revenue = admin.get("/api/finance/revenue" + range).ok().body();
        assertThat(revenue.get("billed").decimalValue()).isGreaterThanOrEqualTo(new java.math.BigDecimal("999999"));

        for (String path : List.of("/api/finance/outstanding", "/api/finance/collections" + range,
                "/api/finance/revenue" + range, "/api/finance/payments?reference=x")) {
            student.api().get(path).expect(403);
        }
        student.api().post("/api/finance/reminders/run", Map.of()).expect(403);
    }

    @Test
    void aReminderGoesOutOncePerDueDate() {
        Person student = newStudent(null);
        Person parent = newGuardian(student.id());
        admin.post("/api/invoices", Map.of("studentId", student.id(), "description", unique("Fee"),
                "amount", "40.00", "dueDate", today.plusDays(2).toString())).ok();

        List<ApiClient.Response> runs = inParallel(4, i -> admin.post("/api/finance/reminders/run", Map.of()));

        assertThat(runs).allMatch(response -> response.status() == 200);
        assertThat(reminders(parent)).isEqualTo(1);
        assertThat(reminders(student)).isEqualTo(1);
    }

    private long scholarship(String type, String mode, String value) {
        return admin.post("/api/scholarships",
                Map.of("name", unique("Award"), "type", type, "mode", mode, "value", value)).id();
    }

    private ApiClient.Response award(long student, long scholarship) {
        return admin.post("/api/students/" + student + "/scholarships",
                Map.of("scholarshipId", scholarship, "validFrom", today.minusDays(1).toString()));
    }

    private ApiClient.Response pay(long invoice, String amount) {
        return admin.post("/api/invoices/" + invoice + "/payments",
                Map.of("amount", amount, "paidDate", today.toString(), "method", "CASH"));
    }

    private Map<String, Object> plan(LocalDate first, String firstAmount, LocalDate second, String secondAmount) {
        return Map.of("installments", List.of(
                Map.of("dueDate", first.toString(), "amount", firstAmount),
                Map.of("dueDate", second.toString(), "amount", secondAmount)));
    }

    private java.math.BigDecimal money(long invoice, String name) {
        return admin.get("/api/invoices/" + invoice).ok().body().get(name).decimalValue();
    }

    private String field(long invoice, String name) {
        return admin.get("/api/invoices/" + invoice).ok().body().get(name).asString();
    }

    private long reminders(Person person) {
        return person.api().get("/api/notifications?size=100").ok().text()
                .split("\"PAYMENT_REMINDER\"", -1).length - 1;
    }
}
