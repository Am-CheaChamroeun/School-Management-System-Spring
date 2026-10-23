package school_management_system.com.school_management_system.holiday;

import java.time.LocalDate;

import lombok.Data;

@Data
public class HolidayResponse {
    private Long id;
    private String name;
    private LocalDate startDate;
    private LocalDate endDate;
    private String description;
}
