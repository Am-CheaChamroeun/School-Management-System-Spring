package school_management_system.com.school_management_system.installment;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface InstallmentRepository extends JpaRepository<Installment, Long> {

    List<Installment> findByInvoiceIdAndSupersededAtIsNullOrderBySequenceAsc(Long invoiceId);

    List<Installment> findByInvoiceIdInAndSupersededAtIsNullOrderBySequenceAsc(Collection<Long> invoiceIds);

    boolean existsByInvoiceIdAndSupersededAtIsNull(Long invoiceId);
}
