package school_management_system.com.school_management_system.invoice;

import java.util.List;
import java.util.Optional;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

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

    public FeeInvoiceGenerationScheduler(
            TermRepository termRepository,
            FeeStructureRepository feeStructureRepository,
            StudentRepository studentRepository,
            InvoiceRepository invoiceRepository) {
        this.termRepository = termRepository;
        this.feeStructureRepository = feeStructureRepository;
        this.studentRepository = studentRepository;
        this.invoiceRepository = invoiceRepository;
    }

    @Scheduled(cron = "0 0 2 * * *")
    public void generateInvoicesForCurrentTerm() {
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

        List<Invoice> newInvoices = students.stream()
                .filter(student -> !invoiceRepository.existsByStudent_IdAndFeeStructure_Id(student.getId(), feeStructure.getId()))
                .map(student -> buildInvoice(student, feeStructure))
                .toList();

        invoiceRepository.saveAll(newInvoices);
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
