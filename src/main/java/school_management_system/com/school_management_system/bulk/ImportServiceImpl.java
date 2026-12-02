package school_management_system.com.school_management_system.bulk;

import school_management_system.com.school_management_system.classroom.ClassRoom;
import school_management_system.com.school_management_system.classroom.ClassRoomRepository;
import school_management_system.com.school_management_system.common.export.Csv;
import school_management_system.com.school_management_system.student.StudentRepository;
import school_management_system.com.school_management_system.student.StudentRequest;
import school_management_system.com.school_management_system.student.StudentService;
import school_management_system.com.school_management_system.teacher.TeacherRepository;
import school_management_system.com.school_management_system.teacher.TeacherRequest;
import school_management_system.com.school_management_system.teacher.TeacherService;
import jakarta.validation.Validator;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ImportServiceImpl implements ImportService {

    private static final List<String> REQUIRED = List.of("firstName", "lastName", "email");
    private static final List<String> STUDENT_OPTIONAL =
            List.of("dateOfBirth", "phoneNumber", "classRoomId", "admissionDate");
    private static final List<String> TEACHER_OPTIONAL = List.of("phoneNumber");
    private static final List<String> EXPORT_ONLY = List.of("id", "status", "classRoom");

    private final StudentService studentService;
    private final TeacherService teacherService;
    private final StudentRepository studentRepository;
    private final TeacherRepository teacherRepository;
    private final ClassRoomRepository classRoomRepository;
    private final Validator validator;

    public ImportServiceImpl(StudentService studentService, TeacherService teacherService,
            StudentRepository studentRepository, TeacherRepository teacherRepository,
            ClassRoomRepository classRoomRepository, Validator validator) {
        this.studentService = studentService;
        this.teacherService = teacherService;
        this.studentRepository = studentRepository;
        this.teacherRepository = teacherRepository;
        this.classRoomRepository = classRoomRepository;
        this.validator = validator;
    }

    @Override
    @Transactional
    public ImportResult importStudents(byte[] content, boolean dryRun) {
        List<CsvTable.Row> rows = CsvTable.parse(content, REQUIRED, STUDENT_OPTIONAL, EXPORT_ONLY);
        RowChecks checks = new RowChecks(validator);
        Set<String> taken = studentRepository.findEmailsInUse(emails(rows));
        List<StudentRequest> requests = new ArrayList<>();
        // Sorted by classroom id, so two imports lock classrooms in the same order.
        Map<Long, List<CsvTable.Row>> rowsByClassRoom = new TreeMap<>();

        for (CsvTable.Row row : rows) {
            if (!row.cellCountMatches()) {
                checks.add(row, null, "The row does not have the same number of cells as the header");
                continue;
            }
            StudentRequest request = new StudentRequest();
            request.setFirstName(row.get("firstName"));
            request.setLastName(row.get("lastName"));
            request.setEmail(row.get("email"));
            request.setPhoneNumber(row.get("phoneNumber"));
            request.setDateOfBirth(checks.date(row, "dateOfBirth"));
            request.setAdmissionDate(checks.date(row, "admissionDate"));
            Long classRoomId = classRoomId(row, checks);
            request.setClassRoomId(classRoomId);
            if (classRoomId != null) {
                rowsByClassRoom.computeIfAbsent(classRoomId, id -> new ArrayList<>()).add(row);
            }
            checkPerson(row, request, taken, "student", checks);
            requests.add(request);
        }
        rowsByClassRoom.forEach((classRoomId, wanted) -> checkSeats(classRoomId, wanted, checks));

        List<ImportError> errors = checks.errors();
        if (dryRun || !errors.isEmpty()) {
            return new ImportResult(dryRun, rows.size(), 0, errors);
        }
        // The ordinary create method, so admission history and seat rules apply to every row.
        requests.forEach(studentService::create);
        return new ImportResult(false, rows.size(), requests.size(), errors);
    }

    @Override
    @Transactional
    public ImportResult importTeachers(byte[] content, boolean dryRun) {
        List<CsvTable.Row> rows = CsvTable.parse(content, REQUIRED, TEACHER_OPTIONAL, EXPORT_ONLY);
        RowChecks checks = new RowChecks(validator);
        Set<String> taken = teacherRepository.findEmailsInUse(emails(rows));
        List<TeacherRequest> requests = new ArrayList<>();

        for (CsvTable.Row row : rows) {
            if (!row.cellCountMatches()) {
                checks.add(row, null, "The row does not have the same number of cells as the header");
                continue;
            }
            TeacherRequest request = new TeacherRequest();
            request.setFirstName(row.get("firstName"));
            request.setLastName(row.get("lastName"));
            request.setEmail(row.get("email"));
            request.setPhoneNumber(row.get("phoneNumber"));
            checkPerson(row, request, taken, "teacher", checks);
            requests.add(request);
        }

        List<ImportError> errors = checks.errors();
        if (dryRun || !errors.isEmpty()) {
            return new ImportResult(dryRun, rows.size(), 0, errors);
        }
        requests.forEach(teacherService::create);
        return new ImportResult(false, rows.size(), requests.size(), errors);
    }

    @Override
    public byte[] studentTemplate() {
        return new Csv("firstName", "lastName", "email", "dateOfBirth", "phoneNumber", "classRoomId",
                "admissionDate").toBytes();
    }

    @Override
    public byte[] teacherTemplate() {
        return new Csv("firstName", "lastName", "email", "phoneNumber").toBytes();
    }

    // ---- Private helpers ----

    private List<String> emails(List<CsvTable.Row> rows) {
        return rows.stream()
                .map(row -> row.get("email"))
                .filter(email -> email != null)
                .map(email -> email.toLowerCase(Locale.ROOT))
                .toList();
    }

    private void checkPerson(CsvTable.Row row, Object request, Set<String> taken, String kind, RowChecks checks) {
        checks.beanRules(row, request);
        checks.uniqueEmailInFile(row);
        String email = row.get("email");
        if (email != null && taken.contains(email.toLowerCase(Locale.ROOT))) {
            checks.add(row, "email", "A " + kind + " with this email already exists");
        }
    }

    private Long classRoomId(CsvTable.Row row, RowChecks checks) {
        String value = row.get("classRoomId");
        if (value == null) {
            return null;
        }
        try {
            return Long.valueOf(value);
        } catch (NumberFormatException e) {
            checks.add(row, "classRoomId", "classRoomId must be a whole number");
            return null;
        }
    }

    /** Counts the whole file against the free seats, so the rows that do not fit are named. */
    private void checkSeats(Long classRoomId, List<CsvTable.Row> wanted, RowChecks checks) {
        ClassRoom classRoom = classRoomRepository.findByIdForUpdate(classRoomId).orElse(null);
        if (classRoom == null) {
            wanted.forEach(row -> checks.add(row, "classRoomId", "There is no classroom with id " + classRoomId));
            return;
        }
        if (classRoom.getCapacity() == null) {
            return;
        }
        long free = Math.max(0, classRoom.getCapacity() - studentRepository.countByClassRoom_Id(classRoomId));
        wanted.stream().skip(free).forEach(row -> checks.add(row, "classRoomId",
                "Classroom " + classRoom.getName() + " has no free seat for this row (" + free + " free)"));
    }
}
