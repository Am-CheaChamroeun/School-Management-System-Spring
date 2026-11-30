package school_management_system.com.school_management_system.invoice;

import school_management_system.com.school_management_system.scholarship.ScholarshipApplier;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import school_management_system.com.school_management_system.common.scheduling.JobLocks;

import school_management_system.com.school_management_system.feestructure.FeeStructure;
import school_management_system.com.school_management_system.feestructure.FeeStructureRepository;
import school_management_system.com.school_management_system.student.Student;
import school_management_system.com.school_management_system.student.StudentRepository;
import school_management_system.com.school_management_system.term.Term;
import school_management_system.com.school_management_system.term.TermRepository;

/**
 * Runs nightly rather than reacting to Term.activate() directly - that keeps
 * this idempotent (safe to re-run) and means a late-added FeeStructure or a
 * late-transferred student still gets billed without anyone having to
 * remember to re-trigger anything.
 */
@Component
public class FeeInvoiceGenerationScheduler {

    private final TermRepository termRepository;
    private final FeeStructureRepository feeStructureRepository;
    private final StudentRepository studentRepository;
    private final InvoiceRepository invoiceRepository;
    private final ScholarshipApplier scholarshipApplier;

    public FeeInvoiceGenerationScheduler(
            TermRepository termRepository,
            FeeStructureRepository feeStructureRepository,
            StudentRepository studentRepository,
            InvoiceRepository invoiceRepository,
            ScholarshipApplier scholarshipApplier) {
        this.termRepository = termRepository;
        this.feeStructureRepository = feeStructureRepository;
        this.studentRepository = studentRepository;
        this.invoiceRepository = invoiceRepository;
        this.scholarshipApplier = scholarshipApplier;
    }

    @Scheduled(cron = "0 0 2 * * *", zone = "${app.time-zone:}")
    @Transactional
    public void generateInvoicesForCurrentTerm() {
        invoiceRepository.acquireJobLock(JobLocks.FEE_INVOICES);
        Optional<Term> currentTerm = termRepository.findByCurrentTrue();
        if (currentTerm.isEmpty()) {
            return;
        }

        List<FeeStructure> feeStructures = feeStructureRepository.findByTerm_Id(currentTerm.get().getId());
        feeStructures.forEach(this::generateMissingInvoices);
    }

    //   ========================= Private Helper Methods ========================

    private void generateMissingInvoices(FeeStructure feeStructure) {
        List<Student> students = studentRepository.findByClassRoom_GradeLevel(feeStructure.getGradeLevel());

        Set<Long> alreadyInvoiced = invoiceRepository.findStudentIdsInvoicedFor(feeStructure.getId());

        List<Invoice> newInvoices = students.stream()
                .filter(student -> !alreadyInvoiced.contains(student.getId()))
                .map(student -> buildInvoice(student, feeStructure))
                .toList();

        scholarshipApplier.apply(invoiceRepository.saveAll(newInvoices));
    }

    private Invoice buildInvoice(Student student, FeeStructure feeStructure) {
        Invoice invoice = new Invoice();
        invoice.setStudent(student);
        invoice.setFeeStructure(feeStructure);
        invoice.setDescription(feeStructure.getDescription());
        invoice.setAmount(feeStructure.getAmount());
        invoice.setDueDate(feeStructure.getTerm().getEndDate());
        invoice.setStatus(InvoiceStatus.UNPAID);
        return invoice;
    }
}
