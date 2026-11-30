package school_management_system.com.school_management_system.invoice;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InvoiceRepository extends JpaRepository<Invoice, Long> {

    List<Invoice> findByStatusInAndDueDateBefore(Collection<InvoiceStatus> statuses, LocalDate date);

    Page<Invoice> findByStudentId(Long studentId, Pageable pageable);

    Page<Invoice> findByStudentIdIn(Collection<Long> studentIds, Pageable pageable);

    List<Invoice> findByStudentIdAndStatusIn(Long studentId, Collection<InvoiceStatus> statuses);

    List<Invoice> findByStatus(InvoiceStatus status);

    boolean existsByStudent_IdAndFeeStructure_Id(Long studentId, Long feeStructureId);
}
