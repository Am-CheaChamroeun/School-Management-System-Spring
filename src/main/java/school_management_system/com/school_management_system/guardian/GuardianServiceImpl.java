package school_management_system.com.school_management_system.guardian;

import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;

import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.Sort;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import school_management_system.com.school_management_system.common.response.PageResponse;
import school_management_system.com.school_management_system.common.response.Paging;
import school_management_system.com.school_management_system.common.security.CurrentUserProvider;
import school_management_system.com.school_management_system.enrollment.StudentSummary;
import school_management_system.com.school_management_system.student.Student;
import school_management_system.com.school_management_system.student.StudentNotFoundException;
import school_management_system.com.school_management_system.student.StudentRepository;

@Service
public class GuardianServiceImpl implements GuardianService {

    private final GuardianRepository guardianRepository;
    private final StudentRepository studentRepository;

    private final CurrentUserProvider currentUserProvider;

    public GuardianServiceImpl(
            GuardianRepository guardianRepository,
            StudentRepository studentRepository,
            CurrentUserProvider currentUserProvider) {
        this.guardianRepository = guardianRepository;
        this.studentRepository = studentRepository;
        this.currentUserProvider = currentUserProvider;
    }

    @Override
    @Transactional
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
    @Transactional(readOnly = true)
    public GuardianResponse getById(Long id) {
        Guardian guardian = findGuardian(id);
        if (!currentUserProvider.isTeacher()) {
            return toResponse(guardian);
        }
        Set<Long> visible = currentUserProvider.getTeacherStudentIds();
        if (guardian.getStudents().stream().noneMatch(student -> visible.contains(student.getId()))) {
            throw new AccessDeniedException("Teachers can only access guardians of students in their own classes");
        }
        return toResponse(guardian, student -> visible.contains(student.getId()));
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<GuardianResponse> getAll(int page, int size) {
        Pageable pageable = Paging.of(page, size, Sort.by("id"));
        if (!currentUserProvider.isTeacher()) {
            return PageResponse.from(guardianRepository.findAll(pageable).map(this::toResponse));
        }
        // A teacher sees only guardians of their own students, and only those children.
        Set<Long> visible = currentUserProvider.getTeacherStudentIds();
        return PageResponse.from(guardianRepository.findDistinctByStudents_IdIn(visible, pageable)
                .map(guardian -> toResponse(guardian, student -> visible.contains(student.getId()))));
    }

    @Override
    @Transactional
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
    @Transactional
    public void delete(Long id) {
        guardianRepository.deleteById(id);
    }

    @Override
    @Transactional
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
        return toResponse(guardian, student -> true);
    }

    private GuardianResponse toResponse(Guardian guardian, Predicate<Student> includedStudent) {
        GuardianResponse response = new GuardianResponse();
        response.setId(guardian.getId());
        response.setFirstName(guardian.getFirstName());
        response.setLastName(guardian.getLastName());
        response.setEmail(guardian.getEmail());
        response.setPhoneNumber(guardian.getPhoneNumber());
        response.setStudents(
                guardian.getStudents().stream()
                        .filter(includedStudent)
                        .map(s -> new StudentSummary(s.getId(), s.getFirstName(), s.getLastName()))
                        .toList());
        return response;
    }
}
