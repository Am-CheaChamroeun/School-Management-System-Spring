package school_management_system.com.school_management_system.holiday;

import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;

public interface HolidayService {

    @PreAuthorize("hasRole('ADMIN')")
    HolidayResponse create(HolidayRequest request);

    HolidayResponse getById(Long id);

    List<HolidayResponse> getAll();

    @PreAuthorize("hasRole('ADMIN')")
    HolidayResponse update(Long id, HolidayRequest request);

    @PreAuthorize("hasRole('ADMIN')")
    void delete(Long id);
}
