package school_management_system.com.school_management_system.student;

import java.time.LocalDate;

import lombok.Data;

@Data
public class StudentResponse {
    private Long id;
    private String firstName;
    private String lastName;
    private String email;
    private LocalDate dateOfBirth;
    private String phoneNumber;
    private ClassRoomSummary classRoom;
    private StudentStatus status;
    private String studentNumber;
    private LocalDate admissionDate;
}
