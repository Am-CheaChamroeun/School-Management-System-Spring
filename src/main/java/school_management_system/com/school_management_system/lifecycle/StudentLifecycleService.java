package school_management_system.com.school_management_system.lifecycle;

import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;

public interface StudentLifecycleService {

    @PreAuthorize("hasRole('ADMIN')")
    StudentHistoryResponse withdraw(Long studentId, WithdrawRequest request);

    @PreAuthorize("hasRole('ADMIN')")
    StudentHistoryResponse reactivate(Long studentId, ReactivateRequest request);

    @PreAuthorize("hasRole('ADMIN')")
    StudentHistoryResponse transfer(Long studentId, TransferRequest request);

    StudentHistoryResponse getHistory(Long studentId);

    @PreAuthorize("hasAnyRole('ADMIN', 'TEACHER')")
    List<HomeroomHistoryEntry> getHomeroomHistory(Long classRoomId);
}
