package school_management_system.com.school_management_system.enrollment;

import school_management_system.com.school_management_system.academicyear.AcademicYearGuard;
import java.time.LocalDate;
import java.util.List;

import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.Sort;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import school_management_system.com.school_management_system.common.response.PageResponse;
import school_management_system.com.school_management_system.common.response.Paging;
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
    private final AcademicYearGuard academicYearGuard;
    private final List<EnrollmentRecords> recordedAgainst;

    public EnrollmentServiceImpl(
            EnrollmentRepository enrollmentRepository,
            StudentRepository studentRepository,
            SubjectRepository subjectRepository,
            TermRepository termRepository,
            CurrentUserProvider currentUserProvider,
            AcademicYearGuard academicYearGuard,
            List<EnrollmentRecords> recordedAgainst) {
        this.enrollmentRepository = enrollmentRepository;
        this.studentRepository = studentRepository;
        this.subjectRepository = subjectRepository;
        this.termRepository = termRepository;
        this.currentUserProvider = currentUserProvider;
        this.academicYearGuard = academicYearGuard;
        this.recordedAgainst = recordedAgainst;
    }

    @Override
    @Transactional
    public EnrollmentResponse create(EnrollmentRequest request) {
        Enrollment enrollment = new Enrollment();
        enrollment.setStudent(findActiveStudent(request.getStudentId()));
        enrollment.setSubject(findSubject(request.getSubjectId()));
        Term term = findTerm(request.getTermId());
        academicYearGuard.assertOpen(term);
        enrollment.setTerm(term);
        enrollment.setEnrolledDate(request.getEnrolledDate());
        enrollment.setStatus(request.getStatus());

        Enrollment saved = enrollmentRepository.save(enrollment);
        return toResponse(saved);
    }

    @Override
    @Transactional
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
    @Transactional(readOnly = true)
    public EnrollmentResponse getById(Long id) {
        Enrollment enrollment = enrollmentRepository.findById(id)
                .orElseThrow(() -> new EnrollmentNotFoundException(id));
        assertCanAccess(enrollment.getStudent().getId());
        return toResponse(enrollment);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<EnrollmentResponse> getAll(int page, int size) {
        Pageable pageable = Paging.of(page, size, Sort.by("id"));
        Page<Enrollment> enrollmentPage;
        if (currentUserProvider.isStudent()) {
            enrollmentPage = enrollmentRepository.findByStudentId(currentUserProvider.getOwnStudentId(), pageable);
        } else if (currentUserProvider.isParent()) {
            enrollmentPage = enrollmentRepository.findByStudent_IdIn(currentUserProvider.getOwnStudentIds(), pageable);
        } else if (currentUserProvider.isTeacher()) {
            enrollmentPage = enrollmentRepository.findByStudent_IdIn(currentUserProvider.getTeacherStudentIds(), pageable);
        } else {
            enrollmentPage = enrollmentRepository.findAll(pageable);
        }
        Page<EnrollmentResponse> responsePage = enrollmentPage.map(this::toResponse);
        return PageResponse.from(responsePage);
    }

    @Override
    @Transactional
    public EnrollmentResponse update(Long id, EnrollmentRequest request) {
        Enrollment enrollment = enrollmentRepository.findById(id)
                .orElseThrow(() -> new EnrollmentNotFoundException(id));
        // Neither the term it is in nor the term it moves to may be closed.
        academicYearGuard.assertOpen(enrollment.getTerm());
        Term term = findTerm(request.getTermId());
        academicYearGuard.assertOpen(term);

        Student student = findStudent(request.getStudentId());
        Subject subject = findSubject(request.getSubjectId());
        boolean subjectChanged = !subject.getId().equals(enrollment.getSubject().getId());
        boolean moved = subjectChanged
                || !student.getId().equals(enrollment.getStudent().getId())
                || enrollment.getTerm() != null && !term.getId().equals(enrollment.getTerm().getId());
        // Grades and attendance belong to this student, subject and term; moving them would rewrite records.
        if (moved) {
            for (EnrollmentRecords records : recordedAgainst) {
                records.assertNone(id);
            }
        }

        enrollment.setStudent(student);
        enrollment.setSubject(subject);
        enrollment.setTerm(term);
        enrollment.setEnrolledDate(request.getEnrolledDate());
        enrollment.setStatus(request.getStatus());
        if (subjectChanged) {
            enrollment.takeSubjectSnapshot();
        }

        Enrollment saved = enrollmentRepository.save(enrollment);
        return toResponse(saved);
    }

    @Override
    @Transactional
    public void delete(Long id) {
        enrollmentRepository.findById(id)
                .ifPresent(enrollment -> academicYearGuard.assertOpen(enrollment.getTerm()));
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
        if (currentUserProvider.isTeacher() && !currentUserProvider.getTeacherStudentIds().contains(studentId)) {
            throw new AccessDeniedException("Teachers can only access enrollments of students in their own classes");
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
