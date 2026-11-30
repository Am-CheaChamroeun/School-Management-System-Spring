package school_management_system.com.school_management_system.invoice;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import school_management_system.com.school_management_system.student.Student;
import school_management_system.com.school_management_system.student.StudentRepository;

/**
 * Proves findByStatusInAndDueDateBefore - the query OverdueInvoiceScheduler
 * relies on - actually runs against a real Postgres and returns the right
 * rows. OverdueInvoiceSchedulerTest mocks InvoiceRepository entirely, so it
 * never exercises the real query.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Testcontainers
class InvoiceRepositoryTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    private InvoiceRepository invoiceRepository;

    @Autowired
    private StudentRepository studentRepository;

    private Student student;

    private Invoice saveInvoice(InvoiceStatus status, LocalDate dueDate) {
        if (student == null) {
            Student newStudent = new Student();
            newStudent.setFirstName("Olivia");
            newStudent.setLastName("Harris");
            newStudent.setEmail("olivia.harris." + UUID.randomUUID() + "@student.school.edu");
            student = studentRepository.save(newStudent);
        }

        Invoice invoice = new Invoice();
        invoice.setStudent(student);
        invoice.setDescription("Term Tuition");
        invoice.setAmount(new BigDecimal("100.00"));
        invoice.setDueDate(dueDate);
        invoice.setStatus(status);
        return invoiceRepository.save(invoice);
    }

    @Test
    void shouldFindOnlyUnpaidOrPartiallyPaidInvoicesPastTheirDueDate() {
        LocalDate today = LocalDate.of(2026, 10, 20);
        LocalDate yesterday = today.minusDays(1);
        LocalDate tomorrow = today.plusDays(1);

        Invoice overdueUnpaid = saveInvoice(InvoiceStatus.UNPAID, yesterday);
        Invoice overduePartiallyPaid = saveInvoice(InvoiceStatus.PARTIALLY_PAID, yesterday);
        saveInvoice(InvoiceStatus.PAID, yesterday);
        saveInvoice(InvoiceStatus.CANCELLED, yesterday);
        saveInvoice(InvoiceStatus.UNPAID, tomorrow);

        List<Invoice> result = invoiceRepository.findByStatusInAndDueDateBefore(
                List.of(InvoiceStatus.UNPAID, InvoiceStatus.PARTIALLY_PAID), today);

        assertThat(result)
                .extracting(Invoice::getId)
                .containsExactlyInAnyOrder(overdueUnpaid.getId(), overduePartiallyPaid.getId());
    }

    @Test
    void shouldReturnEmptyWhenNothingIsOverdue() {
        saveInvoice(InvoiceStatus.PAID, LocalDate.of(2026, 1, 1));

        List<Invoice> result = invoiceRepository.findByStatusInAndDueDateBefore(
                List.of(InvoiceStatus.UNPAID, InvoiceStatus.PARTIALLY_PAID), LocalDate.of(2026, 10, 20));

        assertThat(result).isEmpty();
    }
}
