package school_management_system.com.school_management_system.grade;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import school_management_system.com.school_management_system.common.response.PageResponse;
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

    public GradeServiceImpl(
            GradeRepository gradeRepository,
            EnrollmentRepository enrollmentRepository,
            ApplicationEventPublisher eventPublisher) {
        this.gradeRepository = gradeRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.eventPublisher = eventPublisher;
    }

    @Override
    public GradeResponse create(GradeRequest request) {
        Grade grade = new Grade();
        grade.setEnrollment(findEnrollment(request.getEnrollmentId()));
        grade.setExamType(request.getExamType());
        grade.setScore(request.getScore());
        grade.setExamDate(request.getExamDate());

        Grade saved = gradeRepository.save(grade);
        eventPublisher.publishEvent(toGradePostedEvent(saved));
        return toResponse(saved);
    }

    @Override
    public GradeResponse getById(Long id) {
        Grade grade = gradeRepository.findById(id)
                .orElseThrow(() -> new GradeNotFoundException(id));
        return toResponse(grade);
    }

    @Override
    public PageResponse<GradeResponse> getAll(int page, int size) {
        Page<Grade> gradePage = gradeRepository.findAll(PageRequest.of(page - 1, size));
        Page<GradeResponse> responsePage = gradePage.map(this::toResponse);
        return PageResponse.from(responsePage);
    }

    @Override
    public GradeResponse update(Long id, GradeRequest request) {
        Grade grade = gradeRepository.findById(id)
                .orElseThrow(() -> new GradeNotFoundException(id));

        grade.setEnrollment(findEnrollment(request.getEnrollmentId()));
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

    private Enrollment findEnrollment(Long enrollmentId) {
        return enrollmentRepository.findById(enrollmentId)
                .orElseThrow(() -> new EnrollmentNotFoundException(enrollmentId));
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
                student.getEmail(),
                student.getFirstName(),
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
