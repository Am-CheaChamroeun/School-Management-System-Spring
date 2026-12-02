package school_management_system.com.school_management_system.term;

import java.time.LocalDate;

import lombok.Data;

@Data
public class TermResponse {
    private Long id;
    private String name;
    private LocalDate startDate;
    private LocalDate endDate;
    private boolean current;
    private boolean registrationOpen;
    private Long academicYearId;
}
