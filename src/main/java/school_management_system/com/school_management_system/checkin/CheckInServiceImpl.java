package school_management_system.com.school_management_system.checkin;

import java.time.LocalDateTime;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.stereotype.Service;

import school_management_system.com.school_management_system.common.response.PageResponse;
import school_management_system.com.school_management_system.common.response.Paging;
import school_management_system.com.school_management_system.common.security.CurrentUserProvider;
import school_management_system.com.school_management_system.enrollment.StudentSummary;
import school_management_system.com.school_management_system.student.Student;
import school_management_system.com.school_management_system.student.StudentNotFoundException;
import school_management_system.com.school_management_system.student.StudentRepository;
import school_management_system.com.school_management_system.subject.TeacherSummary;
import school_management_system.com.school_management_system.teacher.Teacher;
import school_management_system.com.school_management_system.teacher.TeacherNotFoundException;
import school_management_system.com.school_management_system.teacher.TeacherRepository;
import school_management_system.com.school_management_system.user.Role;

@Service
public class CheckInServiceImpl implements CheckInService {

    private final CheckInRepository checkInRepository;
    private final StudentRepository studentRepository;
    private final TeacherRepository teacherRepository;
    private final CurrentUserProvider currentUserProvider;
    private final IpAllowlist ipAllowlist;

    public CheckInServiceImpl(
            CheckInRepository checkInRepository,
            StudentRepository studentRepository,
            TeacherRepository teacherRepository,
            CurrentUserProvider currentUserProvider,
            IpAllowlist ipAllowlist) {
        this.checkInRepository = checkInRepository;
        this.studentRepository = studentRepository;
        this.teacherRepository = teacherRepository;
        this.currentUserProvider = currentUserProvider;
        this.ipAllowlist = ipAllowlist;
    }

    @Override
    @Transactional
    public CheckInResponse checkIn(String ipAddress) {
        assertOnCompanyNetwork(ipAddress);

        CheckIn checkIn = new CheckIn();
        if (currentUserProvider.isStudent()) {
            Long studentId = currentUserProvider.getOwnStudentId();
            assertNotAlreadyCheckedIn(checkInRepository.findByStudent_IdAndCheckOutTimeIsNull(studentId));
            checkIn.setRequesterRole(Role.STUDENT);
            checkIn.setStudent(findStudent(studentId));
        } else {
            Long teacherId = currentUserProvider.getOwnTeacherId();
            assertNotAlreadyCheckedIn(checkInRepository.findByTeacher_IdAndCheckOutTimeIsNull(teacherId));
            checkIn.setRequesterRole(Role.TEACHER);
            checkIn.setTeacher(findTeacher(teacherId));
        }

        checkIn.setCheckInTime(LocalDateTime.now());
        checkIn.setCheckInIpAddress(ipAddress);

        CheckIn saved = checkInRepository.save(checkIn);
        return toResponse(saved);
    }

    @Override
    @Transactional
    public CheckInResponse checkOut(String ipAddress) {
        assertOnCompanyNetwork(ipAddress);

        CheckIn checkIn = currentUserProvider.isStudent()
                ? checkInRepository.findByStudent_IdAndCheckOutTimeIsNull(currentUserProvider.getOwnStudentId())
                        .orElseThrow(NoOpenCheckInException::new)
                : checkInRepository.findByTeacher_IdAndCheckOutTimeIsNull(currentUserProvider.getOwnTeacherId())
                        .orElseThrow(NoOpenCheckInException::new);

        checkIn.setCheckOutTime(LocalDateTime.now());
        checkIn.setCheckOutIpAddress(ipAddress);

        CheckIn saved = checkInRepository.save(checkIn);
        return toResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<CheckInResponse> getMine(int page, int size) {
        Pageable pageable = Paging.of(page, size, Sort.by(Sort.Direction.DESC, "checkInTime", "id"));
        Page<CheckIn> checkInPage = currentUserProvider.isStudent()
                ? checkInRepository.findByStudent_Id(currentUserProvider.getOwnStudentId(), pageable)
                : checkInRepository.findByTeacher_Id(currentUserProvider.getOwnTeacherId(), pageable);
        return PageResponse.from(checkInPage.map(this::toResponse));
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<CheckInResponse> getAll(int page, int size) {
        Pageable pageable = Paging.of(page, size, Sort.by(Sort.Direction.DESC, "checkInTime", "id"));
        Page<CheckIn> checkInPage = checkInRepository.findAll(pageable);
        return PageResponse.from(checkInPage.map(this::toResponse));
    }

    //   ========================= Private Helper Methods ========================

    private void assertOnCompanyNetwork(String ipAddress) {
        if (!ipAllowlist.isAllowed(ipAddress)) {
            throw new NotOnCompanyNetworkException();
        }
    }

    private void assertNotAlreadyCheckedIn(Optional<CheckIn> openSession) {
        if (openSession.isPresent()) {
            throw new AlreadyCheckedInException();
        }
    }

    private Student findStudent(Long id) {
        return studentRepository.findById(id)
                .orElseThrow(() -> new StudentNotFoundException(id));
    }

    private Teacher findTeacher(Long id) {
        return teacherRepository.findById(id)
                .orElseThrow(() -> new TeacherNotFoundException(id));
    }

    private CheckInResponse toResponse(CheckIn checkIn) {
        CheckInResponse response = new CheckInResponse();
        response.setId(checkIn.getId());
        response.setRequesterRole(checkIn.getRequesterRole());

        Student student = checkIn.getStudent();
        if (student != null) {
            response.setStudent(new StudentSummary(student.getId(), student.getFirstName(), student.getLastName()));
        }

        Teacher teacher = checkIn.getTeacher();
        if (teacher != null) {
            response.setTeacher(new TeacherSummary(teacher.getId(), teacher.getFirstName(), teacher.getLastName()));
        }

        response.setCheckInTime(checkIn.getCheckInTime());
        response.setCheckInIpAddress(checkIn.getCheckInIpAddress());
        response.setCheckOutTime(checkIn.getCheckOutTime());
        response.setCheckOutIpAddress(checkIn.getCheckOutIpAddress());
        return response;
    }
}
