package school_management_system.com.school_management_system.enrollment;

import java.time.LocalDate;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import school_management_system.com.school_management_system.common.response.PageResponse;
import school_management_system.com.school_management_system.common.security.CurrentUserProvider;
import school_management_system.com.school_management_system.student.Student;
import school_management_system.com.school_management_system.student.StudentNotFoundException;
import school_management_system.com.school_management_system.student.StudentRepository;
import school_management_system.com.school_management_system.student.StudentStatus;
import school_management_system.com.school_management_system.subject.Subject;
import school_management_system.com.school_management_system.subject.SubjectNotFoundException;
import school_management_system.com.school_management_system.subject.SubjectRepository;
import school_management_system.com.school_management_system.teacher.SubjectSummary;
import school_management_system.com.school_management_system.term.NoCurrentTermException;
import school_management_system.com.school_management_system.term.Term;
import school_management_system.com.school_management_system.term.TermNotFoundException;
import school_management_system.com.school_management_system.term.TermRepository;

@Service
public class EnrollmentServiceImpl implements EnrollmentService {

    private final EnrollmentRepository enrollmentRepository;
    private final StudentRepository studentRepository;
    private final SubjectRepository subjectRepository;
    private final TermRepository termRepository;
    private final CurrentUserProvider currentUserProvider;

    public EnrollmentServiceImpl(
            EnrollmentRepository enrollmentRepository,
            StudentRepository studentRepository,
            SubjectRepository subjectRepository,
            TermRepository termRepository,
            CurrentUserProvider currentUserProvider) {
        this.enrollmentRepository = enrollmentRepository;
        this.studentRepository = studentRepository;
        this.subjectRepository = subjectRepository;
        this.termRepository = termRepository;
        this.currentUserProvider = currentUserProvider;
    }

    @Override
    public EnrollmentResponse create(EnrollmentRequest request) {
        Enrollment enrollment = new Enrollment();
        enrollment.setStudent(findActiveStudent(request.getStudentId()));
        enrollment.setSubject(findSubject(request.getSubjectId()));
        enrollment.setTerm(findTerm(request.getTermId()));
        enrollment.setEnrolledDate(request.getEnrolledDate());
        enrollment.setStatus(request.getStatus());

        Enrollment saved = enrollmentRepository.save(enrollment);
        return toResponse(saved);
    }

    @Override
    public EnrollmentResponse selfEnroll(SelfEnrollmentRequest request) {
        Term currentTerm = termRepository.findByCurrentTrue()
                .orElseThrow(NoCurrentTermException::new);
        if (!currentTerm.isRegistrationOpen()) {
            throw new RegistrationClosedException();
        }

        Long studentId = currentUserProvider.getOwnStudentId();
        Subject subject = findSubject(request.getSubjectId());

        if (enrollmentRepository.existsByStudent_IdAndSubject_IdAndTerm_Id(studentId, subject.getId(), currentTerm.getId())) {
            throw new AlreadyEnrolledException(subject.getId());
        }

        Enrollment enrollment = new Enrollment();
        enrollment.setStudent(findActiveStudent(studentId));
        enrollment.setSubject(subject);
        enrollment.setTerm(currentTerm);
        enrollment.setEnrolledDate(LocalDate.now());
        enrollment.setStatus(EnrollmentStatus.ACTIVE);

        Enrollment saved = enrollmentRepository.save(enrollment);
        return toResponse(saved);
    }

    @Override
    public EnrollmentResponse getById(Long id) {
        Enrollment enrollment = enrollmentRepository.findById(id)
                .orElseThrow(() -> new EnrollmentNotFoundException(id));
        assertCanAccess(enrollment.getStudent().getId());
        return toResponse(enrollment);
    }

    @Override
    public PageResponse<EnrollmentResponse> getAll(int page, int size) {
        Pageable pageable = PageRequest.of(page - 1, size);
        Page<Enrollment> enrollmentPage;
        if (currentUserProvider.isStudent()) {
            enrollmentPage = enrollmentRepository.findByStudentId(currentUserProvider.getOwnStudentId(), pageable);
        } else if (currentUserProvider.isParent()) {
            enrollmentPage = enrollmentRepository.findByStudent_IdIn(currentUserProvider.getOwnStudentIds(), pageable);
        } else {
            enrollmentPage = enrollmentRepository.findAll(pageable);
        }
        Page<EnrollmentResponse> responsePage = enrollmentPage.map(this::toResponse);
        return PageResponse.from(responsePage);
    }

    @Override
    public EnrollmentResponse update(Long id, EnrollmentRequest request) {
        Enrollment enrollment = enrollmentRepository.findById(id)
                .orElseThrow(() -> new EnrollmentNotFoundException(id));

        enrollment.setStudent(findStudent(request.getStudentId()));
        enrollment.setSubject(findSubject(request.getSubjectId()));
        enrollment.setTerm(findTerm(request.getTermId()));
        enrollment.setEnrolledDate(request.getEnrolledDate());
        enrollment.setStatus(request.getStatus());

        Enrollment saved = enrollmentRepository.save(enrollment);
        return toResponse(saved);
    }

    @Override
    public void delete(Long id) {
        enrollmentRepository.deleteById(id);
    }

    //   ========================= Private Helper Methods ========================

    private void assertCanAccess(Long studentId) {
        if (currentUserProvider.isStudent() && !studentId.equals(currentUserProvider.getOwnStudentId())) {
            throw new AccessDeniedException("Students can only access their own enrollments");
        }
        if (currentUserProvider.isParent() && !currentUserProvider.getOwnStudentIds().contains(studentId)) {
            throw new AccessDeniedException("Parents can only access their own children's enrollments");
        }
    }

    private Student findStudent(Long studentId) {
        return studentRepository.findById(studentId)
                .orElseThrow(() -> new StudentNotFoundException(studentId));
    }

    // Only for new enrollments - editing an old enrollment of a since-graduated
    // student (e.g. marking it COMPLETED) must still work, so update() uses findStudent.
    private Student findActiveStudent(Long studentId) {
        Student student = findStudent(studentId);
        if (student.getStatus() != StudentStatus.ACTIVE) {
            throw new StudentNotActiveException(studentId, student.getStatus());
        }
        return student;
    }

    private Subject findSubject(Long subjectId) {
        return subjectRepository.findById(subjectId)
                .orElseThrow(() -> new SubjectNotFoundException(subjectId));
    }

    private Term findTerm(Long termId) {
        return termRepository.findById(termId)
                .orElseThrow(() -> new TermNotFoundException(termId));
    }

    private EnrollmentResponse toResponse(Enrollment enrollment) {
        EnrollmentResponse response = new EnrollmentResponse();
        response.setId(enrollment.getId());

        Student student = enrollment.getStudent();
        response.setStudent(new StudentSummary(student.getId(), student.getFirstName(), student.getLastName()));

        Subject subject = enrollment.getSubject();
        response.setSubject(new SubjectSummary(subject.getId(), subject.getName()));

        Term term = enrollment.getTerm();
        if (term != null) {
            response.setTerm(new TermSummary(term.getId(), term.getName()));
        }

        response.setEnrolledDate(enrollment.getEnrolledDate());
        response.setStatus(enrollment.getStatus());
        return response;
    }
}
