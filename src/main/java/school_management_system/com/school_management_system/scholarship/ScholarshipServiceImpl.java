package school_management_system.com.school_management_system.scholarship;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import school_management_system.com.school_management_system.common.exception.ApiException;
import school_management_system.com.school_management_system.common.security.CurrentUserProvider;
import school_management_system.com.school_management_system.common.security.StudentAccessPolicy;
import school_management_system.com.school_management_system.invoice.AdjustmentResponse;
import school_management_system.com.school_management_system.invoice.Invoice;
import school_management_system.com.school_management_system.invoice.InvoiceCancelledException;
import school_management_system.com.school_management_system.invoice.InvoiceNotFoundException;
import school_management_system.com.school_management_system.invoice.InvoiceRepository;
import school_management_system.com.school_management_system.invoice.InvoiceStatus;
import school_management_system.com.school_management_system.student.Student;
import school_management_system.com.school_management_system.student.StudentNotFoundException;
import school_management_system.com.school_management_system.student.StudentRepository;

@Service
public class ScholarshipServiceImpl implements ScholarshipService {

    private final ScholarshipRepository scholarshipRepository;
    private final StudentScholarshipRepository awardRepository;
    private final StudentRepository studentRepository;
    private final InvoiceRepository invoiceRepository;
    private final ScholarshipApplier applier;
    private final CurrentUserProvider currentUserProvider;
    private final Clock clock;

    public ScholarshipServiceImpl(
            ScholarshipRepository scholarshipRepository,
            StudentScholarshipRepository awardRepository,
            StudentRepository studentRepository,
            InvoiceRepository invoiceRepository,
            ScholarshipApplier applier,
            CurrentUserProvider currentUserProvider,
            Clock clock) {
        this.scholarshipRepository = scholarshipRepository;
        this.awardRepository = awardRepository;
        this.studentRepository = studentRepository;
        this.invoiceRepository = invoiceRepository;
        this.applier = applier;
        this.currentUserProvider = currentUserProvider;
        this.clock = clock;
    }

    @Override
    @Transactional
    public ScholarshipResponse create(ScholarshipRequest request) {
        if (scholarshipRepository.existsByNameIgnoreCase(request.name().trim())) {
            throw ApiException.conflict("A scholarship with this name already exists");
        }
        return save(new Scholarship(), request);
    }

    /** Changes apply to invoices from now on; adjustments already made stay as they are. */
    @Override
    @Transactional
    public ScholarshipResponse update(Long id, ScholarshipRequest request) {
        Scholarship scholarship = find(id);
        if (scholarshipRepository.existsByNameIgnoreCaseAndIdNot(request.name().trim(), id)) {
            throw ApiException.conflict("A scholarship with this name already exists");
        }
        return save(scholarship, request);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ScholarshipResponse> getAll() {
        return scholarshipRepository.findAll(Sort.by("name")).stream().map(ScholarshipResponse::from).toList();
    }

    @Override
    @Transactional
    public AwardResponse award(Long studentId, AwardRequest request) {
        Student student = studentRepository.findById(studentId)
                .orElseThrow(() -> new StudentNotFoundException(studentId));
        Scholarship scholarship = find(request.scholarshipId());
        if (!scholarship.isActive()) {
            throw ApiException.conflict("This scholarship is no longer offered");
        }
        if (request.validTo() != null && request.validTo().isBefore(request.validFrom())) {
            throw ApiException.badRequest("validTo must not be before validFrom");
        }
        if (awardRepository.existsByStudent_IdAndScholarship_IdAndRevokedAtIsNull(studentId, scholarship.getId())) {
            throw ApiException.conflict("The student already has this award; revoke it before giving a new one");
        }
        StudentScholarship award = new StudentScholarship();
        award.setStudent(student);
        award.setScholarship(scholarship);
        award.setValidFrom(request.validFrom());
        award.setValidTo(request.validTo());
        award.setAssignedBy(currentUserProvider.getUserIdOrNull());
        award.setAssignedAt(LocalDateTime.now(clock));
        return AwardResponse.from(awardRepository.save(award));
    }

    @Override
    @Transactional(readOnly = true)
    public List<AwardResponse> getAwards(Long studentId) {
        if (!studentRepository.existsById(studentId)) {
            throw new StudentNotFoundException(studentId);
        }
        StudentAccessPolicy.assertCanView(currentUserProvider, studentId);
        return awardRepository.findByStudent_IdOrderByIdAsc(studentId).stream().map(AwardResponse::from).toList();
    }

    @Override
    @Transactional
    public AwardResponse revoke(Long studentId, Long awardId, RevokeRequest request) {
        StudentScholarship award = awardRepository.findById(awardId)
                .filter(found -> found.getStudent().getId().equals(studentId))
                .orElseThrow(() -> ApiException.notFound("Award " + awardId + " was not found"));
        if (award.getRevokedAt() != null) {
            throw ApiException.conflict("This award is already revoked");
        }
        award.setRevokedAt(LocalDateTime.now(clock));
        award.setRevokedBy(currentUserProvider.getUserIdOrNull());
        award.setRevokeReason(request.reason().trim());
        return AwardResponse.from(award);
    }

    @Override
    @Transactional
    public List<AdjustmentResponse> applyToInvoice(Long invoiceId) {
        Invoice invoice = invoiceRepository.findByIdForUpdate(invoiceId)
                .orElseThrow(() -> new InvoiceNotFoundException(invoiceId));
        if (invoice.getStatus() == InvoiceStatus.CANCELLED) {
            throw new InvoiceCancelledException(invoiceId);
        }
        return applier.apply(List.of(invoice)).stream()
                .map(adjustment -> AdjustmentResponse.from(adjustment, invoice))
                .toList();
    }

    //   ========================= Private Helper Methods ========================

    private Scholarship find(Long id) {
        return scholarshipRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("Scholarship " + id + " was not found"));
    }

    private ScholarshipResponse save(Scholarship scholarship, ScholarshipRequest request) {
        if (request.mode() == AwardMode.PERCENT && request.value().compareTo(BigDecimal.valueOf(100)) > 0) {
            throw ApiException.badRequest("A percentage cannot be more than 100");
        }
        scholarship.setName(request.name().trim());
        scholarship.setType(request.type());
        scholarship.setMode(request.mode());
        scholarship.setValue(request.value());
        scholarship.setActive(request.active() == null || request.active());
        return ScholarshipResponse.from(scholarshipRepository.save(scholarship));
    }
}
