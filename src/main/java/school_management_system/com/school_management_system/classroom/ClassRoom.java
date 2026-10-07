package school_management_system.com.school_management_system.classroom;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import school_management_system.com.school_management_system.teacher.Teacher;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "class_rooms")
public class ClassRoom {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String name;
    private Integer gradeLevel;
    private Integer capacity;

    @ManyToOne
    @JoinColumn(name = "teacher_id")
    private Teacher homeroomTeacher;
}
