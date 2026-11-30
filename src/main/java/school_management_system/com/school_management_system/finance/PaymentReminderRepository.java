package school_management_system.com.school_management_system.finance;

import java.time.LocalDate;
import java.time.LocalDateTime;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PaymentReminderRepository extends JpaRepository<PaymentReminder, Long> {

    /** Returns 1 the first time and 0 afterwards. */
    @Modifying
    @Query(value = """
            insert into payment_reminders (invoice_id, due_date, kind, created_at)
            values (:invoiceId, :dueDate, :kind, :createdAt)
            on conflict do nothing
            """, nativeQuery = true)
    int claim(@Param("invoiceId") Long invoiceId, @Param("dueDate") LocalDate dueDate,
            @Param("kind") String kind, @Param("createdAt") LocalDateTime createdAt);
}
