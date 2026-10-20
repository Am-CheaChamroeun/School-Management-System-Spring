package school_management_system.com.school_management_system.invoice;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface PaymentRepository extends JpaRepository<Payment, Long> {

    List<Payment> findByInvoiceId(Long invoiceId);

    boolean existsByInvoiceId(Long invoiceId);
}
