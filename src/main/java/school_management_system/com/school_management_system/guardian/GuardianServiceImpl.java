package school_management_system.com.school_management_system.guardian;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import school_management_system.com.school_management_system.common.response.PageResponse;
import school_management_system.com.school_management_system.enrollment.StudentSummary;
import school_management_system.com.school_management_system.student.Student;
import school_management_system.com.school_management_system.student.StudentNotFoundException;
import school_management_system.com.school_management_system.student.StudentRepository;

@Service
public class GuardianServiceImpl implements GuardianService {

    private final GuardianRepository guardianRepository;
    private final StudentRepository studentRepository;

    public GuardianServiceImpl(GuardianRepository guardianRepository, StudentRepository studentRepository) {
        this.guardianRepository = guardianRepository;
        this.studentRepository = studentRepository;
    }

    @Override
    public GuardianResponse create(GuardianRequest request) {
        Guardian guardian = new Guardian();
        guardian.setFirstName(request.getFirstName());
        guardian.setLastName(request.getLastName());
        guardian.setEmail(request.getEmail());
        guardian.setPhoneNumber(request.getPhoneNumber());

        Guardian saved = guardianRepository.save(guardian);
        return toResponse(saved);
    }

    @Override
    public GuardianResponse getById(Long id) {
        return toResponse(findGuardian(id));
    }

    @Override
    public PageResponse<GuardianResponse> getAll(int page, int size) {
        Page<Guardian> guardianPage = guardianRepository.findAll(PageRequest.of(page - 1, size));
        Page<GuardianResponse> responsePage = guardianPage.map(this::toResponse);
        return PageResponse.from(responsePage);
    }

    @Override
    public GuardianResponse update(Long id, GuardianRequest request) {
        Guardian guardian = findGuardian(id);
        guardian.setFirstName(request.getFirstName());
        guardian.setLastName(request.getLastName());
        guardian.setEmail(request.getEmail());
        guardian.setPhoneNumber(request.getPhoneNumber());

        Guardian saved = guardianRepository.save(guardian);
        return toResponse(saved);
    }

    @Override
    public void delete(Long id) {
        guardianRepository.deleteById(id);
    }

    @Override
    public GuardianResponse assignStudents(Long guardianId, List<Long> studentIds) {
        Guardian guardian = findGuardian(guardianId);

        Set<Student> students = studentIds.stream()
                .map(studentId -> studentRepository.findById(studentId)
                        .orElseThrow(() -> new StudentNotFoundException(studentId)))
                .collect(Collectors.toSet());

        guardian.setStudents(students);

        Guardian saved = guardianRepository.save(guardian);
        return toResponse(saved);
    }

    //   ========================= Private Helper Methods ========================

    private Guardian findGuardian(Long id) {
        return guardianRepository.findById(id)
                .orElseThrow(() -> new GuardianNotFoundException(id));
    }

    private GuardianResponse toResponse(Guardian guardian) {
        GuardianResponse response = new GuardianResponse();
        response.setId(guardian.getId());
        response.setFirstName(guardian.getFirstName());
        response.setLastName(guardian.getLastName());
        response.setEmail(guardian.getEmail());
        response.setPhoneNumber(guardian.getPhoneNumber());
        response.setStudents(
                guardian.getStudents().stream()
                        .map(s -> new StudentSummary(s.getId(), s.getFirstName(), s.getLastName()))
                        .toList());
        return response;
    }
}
