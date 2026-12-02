package school_management_system.com.school_management_system.attendancepolicy;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "attendance_policy")
public class AttendancePolicy {

    @Id
    private Integer id = 1;


    private boolean notifyOnAbsence = true;
    private Integer absenceThreshold;
    private Integer lateThreshold;
    private Integer teacherEditWindowDays;
}
