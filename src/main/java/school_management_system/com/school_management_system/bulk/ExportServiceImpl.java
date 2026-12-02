package school_management_system.com.school_management_system.bulk;

import school_management_system.com.school_management_system.classroom.ClassRoom;
import school_management_system.com.school_management_system.common.export.Csv;
import school_management_system.com.school_management_system.student.Student;
import school_management_system.com.school_management_system.student.StudentRepository;
import school_management_system.com.school_management_system.student.StudentStatus;
import school_management_system.com.school_management_system.teacher.Teacher;
import school_management_system.com.school_management_system.teacher.TeacherRepository;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class ExportServiceImpl implements ExportService {

    private final StudentRepository studentRepository;
    private final TeacherRepository teacherRepository;

    public ExportServiceImpl(StudentRepository studentRepository, TeacherRepository teacherRepository) {
        this.studentRepository = studentRepository;
        this.teacherRepository = teacherRepository;
    }

    @Override
    public byte[] students(StudentStatus status, Long classRoomId) {
        Csv csv = new Csv("id", "firstName", "lastName", "email", "dateOfBirth", "phoneNumber", "classRoomId",
                "classRoom", "admissionDate", "status");
        for (Student s : studentRepository.findForExport(status, classRoomId)) {
            ClassRoom classRoom = s.getClassRoom();
            csv.row(s.getId(), s.getFirstName(), s.getLastName(), s.getEmail(), s.getDateOfBirth(),
                    s.getPhoneNumber(), classRoom == null ? null : classRoom.getId(),
                    classRoom == null ? null : classRoom.getName(), s.getAdmissionDate(), s.getStatus());
        }
        return csv.toBytes();
    }

    @Override
    public byte[] teachers() {
        Csv csv = new Csv("id", "firstName", "lastName", "email", "phoneNumber");
        for (Teacher t : teacherRepository.findAll(Sort.by("id"))) {
            csv.row(t.getId(), t.getFirstName(), t.getLastName(), t.getEmail(), t.getPhoneNumber());
        }
        return csv.toBytes();
    }
}
