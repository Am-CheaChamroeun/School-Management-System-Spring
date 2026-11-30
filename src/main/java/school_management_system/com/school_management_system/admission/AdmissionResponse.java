package school_management_system.com.school_management_system.admission;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record AdmissionResponse(
        Long id,
        Long academicYearId,
        String firstName,
        String lastName,
        String email,
        LocalDate dateOfBirth,
        String phoneNumber,
        Integer desiredGradeLevel,
        String guardianName,
        String guardianRelationship,
        String guardianPhoneNumber,
        String notes,
        AdmissionStatus status,
        String reviewNote,
        LocalDateTime decidedAt,
        Long studentId,
        LocalDateTime createdAt) {
}
