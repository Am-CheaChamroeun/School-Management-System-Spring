package school_management_system.com.school_management_system.admission;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Set;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import school_management_system.com.school_management_system.academicyear.AcademicYear;
import school_management_system.com.school_management_system.academicyear.AcademicYearRepository;
import school_management_system.com.school_management_system.academicyear.AcademicYearStatus;
import school_management_system.com.school_management_system.classroom.ClassRoom;
import school_management_system.com.school_management_system.classroom.ClassRoomSeats;
import school_management_system.com.school_management_system.common.exception.ApiException;
import school_management_system.com.school_management_system.common.response.PageResponse;
import school_management_system.com.school_management_system.common.response.Paging;
import school_management_system.com.school_management_system.common.security.CurrentUserProvider;
import school_management_system.com.school_management_system.emergencycontact.EmergencyContact;
import school_management_system.com.school_management_system.emergencycontact.EmergencyContactRepository;
import school_management_system.com.school_management_system.lifecycle.LifecycleRecorder;
import school_management_system.com.school_management_system.student.Student;
import school_management_system.com.school_management_system.student.StudentRepository;

@Service
public class AdmissionServiceImpl implements AdmissionService {

    private static final Set<AdmissionStatus> UNDECIDED =
            Set.of(AdmissionStatus.SUBMITTED, AdmissionStatus.UNDER_REVIEW);
    private static final Set<AdmissionStatus> OPEN =
            Set.of(AdmissionStatus.SUBMITTED, AdmissionStatus.UNDER_REVIEW, AdmissionStatus.ACCEPTED);

    private final AdmissionRepository admissionRepository;
    private final AcademicYearRepository academicYearRepository;
    private final StudentRepository studentRepository;
    private final EmergencyContactRepository contactRepository;
    private final ClassRoomSeats seats;
    private final LifecycleRecorder recorder;
    private final CurrentUserProvider currentUserProvider;
    private final Clock clock;

    public AdmissionServiceImpl(
            AdmissionRepository admissionRepository,
            AcademicYearRepository academicYearRepository,
            StudentRepository studentRepository,
            EmergencyContactRepository contactRepository,
            ClassRoomSeats seats,
            LifecycleRecorder recorder,
            CurrentUserProvider currentUserProvider,
            Clock clock) {
        this.admissionRepository = admissionRepository;
        this.academicYearRepository = academicYearRepository;
        this.studentRepository = studentRepository;
        this.contactRepository = contactRepository;
        this.seats = seats;
        this.recorder = recorder;
        this.currentUserProvider = currentUserProvider;
        this.clock = clock;
    }

    @Override
    @Transactional
    public AdmissionResponse create(AdmissionRequest request) {
        String email = request.email().trim();
        if (studentRepository.existsByEmailIgnoreCase(email)) {
            throw ApiException.conflict("A student with this email already exists");
        }
        AdmissionApplication application = new AdmissionApplication();
        if (request.academicYearId() != null) {
            application.setAcademicYear(findOpenYear(request.academicYearId()));
        }
        application.setFirstName(request.firstName().trim());
        application.setLastName(request.lastName().trim());
        application.setEmail(email);
        application.setDateOfBirth(request.dateOfBirth());
        application.setPhoneNumber(request.phoneNumber());
        application.setDesiredGradeLevel(request.desiredGradeLevel());
        application.setGuardianName(request.guardianName().trim());
        application.setGuardianRelationship(request.guardianRelationship().trim());
        application.setGuardianPhoneNumber(request.guardianPhoneNumber().trim());
        application.setNotes(request.notes());
        application.setCreatedAt(LocalDateTime.now(clock));
        // Flushed now so that a second open application for the same email is reported here.
        return toResponse(admissionRepository.saveAndFlush(application));
    }

    @Override
    @Transactional(readOnly = true)
    public AdmissionResponse getById(Long id) {
        return toResponse(admissionRepository.findById(id).orElseThrow(() -> notFound(id)));
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<AdmissionResponse> getAll(AdmissionStatus status, int page, int size) {
        Pageable pageable = Paging.of(page, size, Sort.by("id"));
        Page<AdmissionApplication> applications = status == null
                ? admissionRepository.findAll(pageable)
                : admissionRepository.findByStatus(status, pageable);
        return PageResponse.from(applications.map(this::toResponse));
    }

    @Override
    @Transactional
    public AdmissionResponse startReview(Long id) {
        return decide(id, Set.of(AdmissionStatus.SUBMITTED), AdmissionStatus.UNDER_REVIEW, null);
    }

    @Override
    @Transactional
    public AdmissionResponse accept(Long id, DecisionRequest request) {
        return decide(id, UNDECIDED, AdmissionStatus.ACCEPTED, request.note());
    }

    @Override
    @Transactional
    public AdmissionResponse reject(Long id, DecisionRequest request) {
        return decide(id, UNDECIDED, AdmissionStatus.REJECTED, request.note());
    }

    @Override
    @Transactional
    public AdmissionResponse withdraw(Long id, DecisionRequest request) {
        return decide(id, OPEN, AdmissionStatus.WITHDRAWN, request.note());
    }

    @Override
    @Transactional
    public AdmissionResponse enroll(Long id, EnrollApplicantRequest request) {
        AdmissionApplication application = lock(id, Set.of(AdmissionStatus.ACCEPTED));
        if (studentRepository.existsByEmailIgnoreCase(application.getEmail())) {
            throw ApiException.conflict("A student with this email already exists");
        }
        Student student = new Student();
        student.setFirstName(application.getFirstName());
        student.setLastName(application.getLastName());
        student.setEmail(application.getEmail());
        student.setDateOfBirth(application.getDateOfBirth());
        student.setPhoneNumber(application.getPhoneNumber());
        student.setAdmissionDate(request.admissionDate() != null ? request.admissionDate() : LocalDate.now(clock));
        if (request.classRoomId() != null) {
            ClassRoom classRoom = seats.claim(request.classRoomId());
            if (!application.getDesiredGradeLevel().equals(classRoom.getGradeLevel())) {
                throw ApiException.badRequest("The classroom is for grade " + classRoom.getGradeLevel()
                        + ", the application is for grade " + application.getDesiredGradeLevel());
            }
            student.setClassRoom(classRoom);
        }
        Student saved = studentRepository.saveAndFlush(student);
        recorder.statusChanged(saved, null, saved.getAdmissionDate(), "Admitted from application " + id);
        recorder.movedTo(saved, saved.getClassRoom(), saved.getAdmissionDate(), "Admission");

        EmergencyContact contact = new EmergencyContact();
        contact.setStudent(saved);
        contact.setName(application.getGuardianName());
        contact.setRelationship(application.getGuardianRelationship());
        contact.setPhoneNumber(application.getGuardianPhoneNumber());
        contactRepository.save(contact);

        application.setStatus(AdmissionStatus.ENROLLED);
        application.setStudentId(saved.getId());
        return toResponse(application);
    }

    //   ========================= Private Helper Methods ========================

    private AdmissionResponse decide(Long id, Set<AdmissionStatus> from, AdmissionStatus to, String note) {
        AdmissionApplication application = lock(id, from);
        application.setStatus(to);
        application.setReviewNote(note);
        application.setReviewedBy(currentUserProvider.getUserIdOrNull());
        if (to != AdmissionStatus.UNDER_REVIEW) {
            application.setDecidedAt(LocalDateTime.now(clock));
        }
        return toResponse(application);
    }

    private AdmissionApplication lock(Long id, Set<AdmissionStatus> allowed) {
        AdmissionApplication application = admissionRepository.findByIdForUpdate(id).orElseThrow(() -> notFound(id));
        if (!allowed.contains(application.getStatus())) {
            throw ApiException.conflict("This is not possible while the application is " + application.getStatus());
        }
        return application;
    }

    private AcademicYear findOpenYear(Long id) {
        AcademicYear year = academicYearRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("Academic year " + id + " was not found"));
        if (year.getStatus() == AcademicYearStatus.CLOSED) {
            throw ApiException.conflict("Applications cannot be added to a closed academic year");
        }
        return year;
    }

    private ApiException notFound(Long id) {
        return ApiException.notFound("Admission application " + id + " was not found");
    }

    private AdmissionResponse toResponse(AdmissionApplication a) {
        return new AdmissionResponse(a.getId(), a.getAcademicYear() != null ? a.getAcademicYear().getId() : null,
                a.getFirstName(), a.getLastName(), a.getEmail(), a.getDateOfBirth(), a.getPhoneNumber(),
                a.getDesiredGradeLevel(), a.getGuardianName(), a.getGuardianRelationship(),
                a.getGuardianPhoneNumber(), a.getNotes(), a.getStatus(), a.getReviewNote(), a.getDecidedAt(),
                a.getStudentId(), a.getCreatedAt());
    }
}
