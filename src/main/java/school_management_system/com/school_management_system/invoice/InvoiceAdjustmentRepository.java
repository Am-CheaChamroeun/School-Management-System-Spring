package school_management_system.com.school_management_system.invoice;

import org.springframework.data.jpa.repository.EntityGraph;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface InvoiceAdjustmentRepository extends JpaRepository<InvoiceAdjustment, Long> {

    List<InvoiceAdjustment> findByInvoiceIdOrderByIdAsc(Long invoiceId);

    boolean existsByInvoiceId(Long invoiceId);

    Optional<InvoiceAdjustment> findByIdempotencyKey(String idempotencyKey);

    List<InvoiceAdjustment> findByInvoiceIdIn(Collection<Long> invoiceIds);

    @EntityGraph(attributePaths = "invoice")
    List<InvoiceAdjustment> findByCreatedAtBetween(LocalDateTime from, LocalDateTime to);
}
