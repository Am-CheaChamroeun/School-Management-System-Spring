package school_management_system.com.school_management_system.dashboard;

import org.springframework.security.access.prepost.PreAuthorize;

public interface DashboardService {

    @PreAuthorize("hasRole('ADMIN')")
    AdminDashboardResponse getAdminDashboard();
}
