package school_management_system.com.school_management_system;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import school_management_system.com.school_management_system.support.ApiTestBase;
import tools.jackson.databind.JsonNode;

/** The reports are added up in SQL; these pin the money rules they have to keep. */
class FinanceReportQueryApiTest extends ApiTestBase {

    private final LocalDate today = LocalDate.now();

    @Test
    void reportsKeepPlansPartialPaymentsReductionsAndReversals() {
        String range = "?from=" + today + "&to=" + today;
        JsonNode collectionsBefore = admin.get("/api/finance/collections" + range).ok().body();
        JsonNode revenueBefore = admin.get("/api/finance/revenue" + range).ok().body();
        JsonNode dashboardBefore = admin.get("/api/admin/dashboard").ok().body();
        JsonNode outstandingBefore = admin.get("/api/finance/outstanding").ok().body();

        long student = newStudent(null).id();

        // A plan of 3 x 100, a part payment and a discount: the discount comes off the end.
        long planned = invoice(student, "300.00", today.minusDays(100));
        plan(planned, today.minusDays(100), "100.00", today.minusDays(40), "100.00", today.plusDays(20), "100.00");
        pay(planned, "150.00", "CASH");
        adjust(planned, "DISCOUNT", "30.00");

        // No plan: paid in full, then part of it given back.
        long refunded = invoice(student, "80.00", today.minusDays(10));
        long payment = pay(refunded, "80.00", "CARD");
        admin.post("/api/invoices/" + refunded + "/payments/" + payment + "/reverse",
                Map.of("reason", "Partly refunded", "amount", "30.00")).ok();

        long cancelled = invoice(student, "500.00", today.minusDays(5));
        admin.patch("/api/invoices/" + cancelled + "/cancel", Map.of("reason", "Raised twice")).ok();
        invoice(student, "20.00", today.minusDays(95));

        // A charge after the plan was agreed goes on the last installment.
        long charged = invoice(student, "100.00", today.minusDays(70));
        plan(charged, today.minusDays(70), "50.00", today.plusDays(5), "50.00");
        adjust(charged, "CHARGE", "25.00");

        // A reduction larger than the last installment carries on into the one before it.
        long reduced = invoice(student, "30.00", today);
        plan(reduced, today, "10.00", today.plusDays(1), "10.00", today.plusDays(2), "10.00");
        adjust(reduced, "CREDIT", "15.00");

        JsonNode row = rowOf(student);
        JsonNode balance = row.get("balance");
        assertMoney(balance, "notYetDue", "160.00"); // 70 + 75 + 10 + 5
        assertMoney(balance, "days1To30", "30.00");
        assertMoney(balance, "days31To60", "50.00");
        assertMoney(balance, "days61To90", "50.00");
        assertMoney(balance, "over90Days", "20.00");
        assertMoney(balance, "total", "310.00");
        assertThat(row.get("oldestDueDate").asString()).isEqualTo(today.minusDays(95).toString());

        JsonNode outstanding = admin.get("/api/finance/outstanding").ok().body();
        assertDelta(outstandingBefore.get("totals"), outstanding.get("totals"), "total", "310.00");
        JsonNode pastTheEnd = admin.get("/api/finance/outstanding?page=100000").ok().body();
        assertThat(pastTheEnd.get("students").get("data")).isEmpty();
        assertThat(pastTheEnd.get("students").get("metadata").get("totalElements").asLong())
                .isEqualTo(outstanding.get("students").get("metadata").get("totalElements").asLong());
        assertDelta(outstanding.get("totals"), pastTheEnd.get("totals"), "total", "0");

        JsonNode collections = admin.get("/api/finance/collections" + range).ok().body();
        assertDelta(collectionsBefore, collections, "received", "230.00");
        assertDelta(collectionsBefore, collections, "reversed", "30.00");
        assertDelta(collectionsBefore, collections, "net", "200.00");
        assertThat(methodNet(collections, "CARD").subtract(methodNet(collectionsBefore, "CARD")))
                .isEqualByComparingTo("50.00");
        assertThat(collections.get("byMonth")).hasSize(1);

        JsonNode revenue = admin.get("/api/finance/revenue" + range).ok().body();
        assertDelta(revenueBefore, revenue, "billed", "530.00");
        assertDelta(revenueBefore, revenue, "extraCharges", "25.00");
        assertDelta(revenueBefore, revenue, "discounts", "30.00");
        assertDelta(revenueBefore, revenue, "credits", "15.00");
        assertDelta(revenueBefore, revenue, "netBilled", "510.00");
        assertDelta(revenueBefore, revenue, "collected", "200.00");

        // Overdue: the first plan (120), the refund (30) and the charged plan (125). The old fee
        // of 20 waits for the nightly job before its status changes.
        JsonNode dashboard = admin.get("/api/admin/dashboard").ok().body();
        assertThat(dashboard.get("overdueInvoiceCount").asLong()
                - dashboardBefore.get("overdueInvoiceCount").asLong()).isEqualTo(3);
        assertDelta(dashboardBefore, dashboard, "overdueInvoiceTotalAmount", "275.00");
    }

    private JsonNode rowOf(long student) {
        for (int page = 1;; page++) {
            JsonNode data = admin.get("/api/finance/outstanding?size=100&page=" + page).ok().body()
                    .get("students").get("data");
            assertThat(data).as("student %s is in the report", student).isNotEmpty();
            for (JsonNode item : data) {
                if (item.get("studentId").asLong() == student) {
                    return item;
                }
            }
        }
    }

    private long invoice(long student, String amount, LocalDate due) {
        return admin.post("/api/invoices", Map.of("studentId", student, "description", unique("Fee"),
                "amount", amount, "dueDate", due.toString())).id();
    }

    private void plan(long invoice, Object... datesAndAmounts) {
        List<Map<String, String>> lines = new ArrayList<>();
        for (int i = 0; i < datesAndAmounts.length; i += 2) {
            lines.add(Map.of("dueDate", datesAndAmounts[i].toString(), "amount", (String) datesAndAmounts[i + 1]));
        }
        admin.put("/api/invoices/" + invoice + "/installments", Map.of("installments", lines)).ok();
    }

    private long pay(long invoice, String amount, String method) {
        return admin.post("/api/invoices/" + invoice + "/payments",
                Map.of("amount", amount, "paidDate", today.toString(), "method", method)).id();
    }

    private void adjust(long invoice, String type, String amount) {
        admin.post("/api/invoices/" + invoice + "/adjustments",
                Map.of("type", type, "amount", amount, "reason", "Test")).ok();
    }

    private static BigDecimal methodNet(JsonNode report, String method) {
        for (JsonNode item : report.get("byMethod")) {
            if (item.get("method").asString().equals(method)) {
                return item.get("net").decimalValue();
            }
        }
        return BigDecimal.ZERO;
    }

    private static void assertMoney(JsonNode node, String field, String expected) {
        assertThat(node.get(field).decimalValue()).as(field).isEqualByComparingTo(expected);
    }

    private static void assertDelta(JsonNode before, JsonNode after, String field, String expected) {
        assertThat(after.get(field).decimalValue().subtract(before.get(field).decimalValue()))
                .as(field).isEqualByComparingTo(expected);
    }
}
