package school_management_system.com.school_management_system.grade;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import school_management_system.com.school_management_system.common.response.PageResponse;
import school_management_system.com.school_management_system.common.security.CurrentUserProvider;
import school_management_system.com.school_management_system.enrollment.Enrollment;
import school_management_system.com.school_management_system.enrollment.EnrollmentNotFoundException;
import school_management_system.com.school_management_system.enrollment.EnrollmentRepository;
import school_management_system.com.school_management_system.enrollment.StudentSummary;
import school_management_system.com.school_management_system.student.Student;
import school_management_system.com.school_management_system.subject.Subject;
import school_management_system.com.school_management_system.teacher.SubjectSummary;

@Service
public class GradeServiceImpl implements GradeService {

    private final GradeRepository gradeRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final CurrentUserProvider currentUserProvider;

    public GradeServiceImpl(
            GradeRepository gradeRepository,
            EnrollmentRepository enrollmentRepository,
            ApplicationEventPublisher eventPublisher,
            CurrentUserProvider currentUserProvider) {
        this.gradeRepository = gradeRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.eventPublisher = eventPublisher;
        this.currentUserProvider = currentUserProvider;
    }

    @Override
    public GradeResponse create(GradeRequest request) {
        Enrollment enrollment = findEnrollment(request.getEnrollmentId());
        assertTeacherOwnsSubject(enrollment.getSubject());

        Grade grade = new Grade();
        grade.setEnrollment(enrollment);
        grade.setExamType(request.getExamType());
        grade.setScore(request.getScore());
        grade.setExamDate(request.getExamDate());

        Grade saved = gradeRepository.save(grade);
        eventPublisher.publishEvent(toGradePostedEvent(saved));
        return toResponse(saved);
    }

    @Override
    public List<GradeResponse> createBulk(BulkGradeRequest request) {
        List<Long> enrollmentIds = request.getEntries().stream()
                .map(BulkGradeEntry::getEnrollmentId)
                .toList();
        Map<Long, Enrollment> enrollmentsById = findEnrollments(enrollmentIds);
        Subject subject = assertSingleSubject(enrollmentsById.values());
        assertTeacherOwnsSubject(subject);

        List<Grade> grades = request.getEntries().stream()
                .map(entry -> {
                    Grade grade = new Grade();
                    grade.setEnrollment(enrollmentsById.get(entry.getEnrollmentId()));
                    grade.setExamType(request.getExamType());
                    grade.setScore(entry.getScore());
                    grade.setExamDate(request.getExamDate());
                    return grade;
                })
                .toList();

        List<Grade> saved = gradeRepository.saveAll(grades);
        saved.forEach(grade -> eventPublisher.publishEvent(toGradePostedEvent(grade)));
        return saved.stream().map(this::toResponse).toList();
    }

    @Override
    public GradeResponse getById(Long id) {
        Grade grade = gradeRepository.findById(id)
                .orElseThrow(() -> new GradeNotFoundException(id));
        assertCanAccess(grade.getEnrollment().getStudent().getId());
        return toResponse(grade);
    }

    @Override
    public PageResponse<GradeResponse> getAll(int page, int size) {
        Pageable pageable = PageRequest.of(page - 1, size);
        Page<Grade> gradePage;
        if (currentUserProvider.isStudent()) {
            gradePage = gradeRepository.findByEnrollment_Student_Id(currentUserProvider.getOwnStudentId(), pageable);
        } else if (currentUserProvider.isParent()) {
            gradePage = gradeRepository.findByEnrollment_Student_IdIn(currentUserProvider.getOwnStudentIds(), pageable);
        } else {
            gradePage = gradeRepository.findAll(pageable);
        }
        Page<GradeResponse> responsePage = gradePage.map(this::toResponse);
        return PageResponse.from(responsePage);
    }

    @Override
    public GradeResponse update(Long id, GradeRequest request) {
        Grade grade = gradeRepository.findById(id)
                .orElseThrow(() -> new GradeNotFoundException(id));

        Enrollment enrollment = findEnrollment(request.getEnrollmentId());
        assertTeacherOwnsSubject(enrollment.getSubject());

        grade.setEnrollment(enrollment);
        grade.setExamType(request.getExamType());
        grade.setScore(request.getScore());
        grade.setExamDate(request.getExamDate());

        Grade saved = gradeRepository.save(grade);
        return toResponse(saved);
    }

    @Override
    public void delete(Long id) {
        gradeRepository.deleteById(id);
    }

    //   ========================= Private Helper Methods ========================

    private void assertCanAccess(Long studentId) {
        if (currentUserProvider.isStudent() && !studentId.equals(currentUserProvider.getOwnStudentId())) {
            throw new AccessDeniedException("Students can only access their own grades");
        }
        if (currentUserProvider.isParent() && !currentUserProvider.getOwnStudentIds().contains(studentId)) {
            throw new AccessDeniedException("Parents can only access their own children's grades");
        }
    }

    private void assertTeacherOwnsSubject(Subject subject) {
        if (currentUserProvider.isTeacher() && !currentUserProvider.teacherTeachesSubject(subject.getId())) {
            throw new AccessDeniedException("Teachers can only post grades for subjects they teach");
        }
    }

    private Enrollment findEnrollment(Long enrollmentId) {
        return enrollmentRepository.findById(enrollmentId)
                .orElseThrow(() -> new EnrollmentNotFoundException(enrollmentId));
    }

    private Map<Long, Enrollment> findEnrollments(List<Long> enrollmentIds) {
        List<Enrollment> enrollments = enrollmentRepository.findAllById(enrollmentIds);
        if (enrollments.size() != enrollmentIds.stream().distinct().count()) {
            Set<Long> foundIds = enrollments.stream().map(Enrollment::getId).collect(Collectors.toSet());
            Long missingId = enrollmentIds.stream().filter(id -> !foundIds.contains(id)).findFirst().orElseThrow();
            throw new EnrollmentNotFoundException(missingId);
        }
        return enrollments.stream().collect(Collectors.toMap(Enrollment::getId, enrollment -> enrollment));
    }

    private Subject assertSingleSubject(Collection<Enrollment> enrollments) {
        Set<Long> subjectIds = enrollments.stream().map(e -> e.getSubject().getId()).collect(Collectors.toSet());
        if (subjectIds.size() != 1) {
            throw new BulkGradeSubjectMismatchException();
        }
        return enrollments.iterator().next().getSubject();
    }

    private String computeLetterGrade(int score) {
        if (score >= 90) {
            return "A";
        }
        if (score >= 80) {
            return "B";
        }
        if (score >= 70) {
            return "C";
        }
        if (score >= 60) {
            return "D";
        }
        return "F";
    }

    private GradePostedEvent toGradePostedEvent(Grade grade) {
        Enrollment enrollment = grade.getEnrollment();
        Student student = enrollment.getStudent();
        Subject subject = enrollment.getSubject();

        return new GradePostedEvent(
                student.getId(),
                student.getEmail(),
                student.getFirstName(),
                student.getUser() != null ? student.getUser().getId() : null,
                subject.getName(),
                grade.getExamType(),
                grade.getScore(),
                computeLetterGrade(grade.getScore()),
                grade.getExamDate());
    }

    private GradeResponse toResponse(Grade grade) {
        GradeResponse response = new GradeResponse();
        response.setId(grade.getId());

        Enrollment enrollment = grade.getEnrollment();
        response.setEnrollmentId(enrollment.getId());

        Student student = enrollment.getStudent();
        response.setStudent(new StudentSummary(student.getId(), student.getFirstName(), student.getLastName()));

        Subject subject = enrollment.getSubject();
        response.setSubject(new SubjectSummary(subject.getId(), subject.getName()));

        response.setExamType(grade.getExamType());
        response.setScore(grade.getScore());
        response.setLetterGrade(computeLetterGrade(grade.getScore()));
        response.setExamDate(grade.getExamDate());
        return response;
    }
}
