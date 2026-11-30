package school_management_system.com.school_management_system.invoice;

import java.time.LocalDateTime;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

public interface InvoiceRepository extends JpaRepository<Invoice, Long> {

    /**
     * Locks the invoice row until the transaction ends. Every change to an
     * invoice's money goes through this, so two changes cannot overlap.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from Invoice i where i.id = :id")
    Optional<Invoice> findByIdForUpdate(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    List<Invoice> findByStatusInAndDueDateBefore(Collection<InvoiceStatus> statuses, LocalDate date);

    /** Marked overdue by a payment or edit, but nobody has been told yet. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    List<Invoice> findByStatusAndOverdueNotifiedAtIsNull(InvoiceStatus status);

    @EntityGraph(attributePaths = { "student", "feeStructure" })
    Page<Invoice> findByStudentId(Long studentId, Pageable pageable);

    @EntityGraph(attributePaths = { "student", "feeStructure" })
    Page<Invoice> findByStudentIdIn(Collection<Long> studentIds, Pageable pageable);

    List<Invoice> findByStudentIdAndStatusIn(Long studentId, Collection<InvoiceStatus> statuses);

    @EntityGraph(attributePaths = { "student", "feeStructure" })
    List<Invoice> findByStatus(InvoiceStatus status);

    /** Includes cancelled invoices, so a cancelled fee is not billed again. */
    @Query("select i.student.id from Invoice i where i.feeStructure.id = :feeStructureId")
    Set<Long> findStudentIdsInvoicedFor(@Param("feeStructureId") Long feeStructureId);

    /** Held until the transaction ends, so two app instances never run the same job at once. */
    @Query(value = "select cast(pg_advisory_xact_lock(:key) as text)", nativeQuery = true)
    String acquireJobLock(@Param("key") long key);

    List<Invoice> findByStudentIdOrderByIdAsc(Long studentId);

    @Query("""
            select i from Invoice i join fetch i.student
            where i.status <> school_management_system.com.school_management_system.invoice.InvoiceStatus.CANCELLED
              and i.amount + i.adjustmentAmount > i.paidAmount
            order by i.student.id, i.dueDate, i.id
            """)
    List<Invoice> findOutstanding();

    List<Invoice> findByCreatedAtBetween(LocalDateTime from, LocalDateTime to);

    @Query("""
            select i from Invoice i join fetch i.student
            where i.status <> school_management_system.com.school_management_system.invoice.InvoiceStatus.CANCELLED
              and i.amount + i.adjustmentAmount > i.paidAmount
              and i.dueDate between :from and :to
            order by i.id
            """)
    List<Invoice> findUnpaidDueBetween(@Param("from") LocalDate from, @Param("to") LocalDate to);

    List<Invoice> findByStudent_IdInAndStatusInAndDueDateBetween(
            Collection<Long> studentIds, Collection<InvoiceStatus> statuses, LocalDate from, LocalDate to);
}
