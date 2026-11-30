package school_management_system.com.school_management_system.invoice;

import org.springframework.data.jpa.repository.EntityGraph;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface PaymentRepository extends JpaRepository<Payment, Long> {

    List<Payment> findByInvoiceId(Long invoiceId);

    boolean existsByInvoiceId(Long invoiceId);

    Optional<Payment> findByIdempotencyKey(String idempotencyKey);

    List<Payment> findByInvoiceIdIn(Collection<Long> invoiceIds);

    @EntityGraph(attributePaths = {"invoice", "invoice.student"})
    List<Payment> findByPaidDateBetweenOrderByPaidDateAscIdAsc(LocalDate from, LocalDate to);

    @EntityGraph(attributePaths = {"invoice", "invoice.student"})
    List<Payment> findByReferenceIgnoreCaseOrderByIdAsc(String reference);
}
