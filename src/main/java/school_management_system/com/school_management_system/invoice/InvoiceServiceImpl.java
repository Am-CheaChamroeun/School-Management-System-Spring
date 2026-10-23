package school_management_system.com.school_management_system.invoice;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import school_management_system.com.school_management_system.common.response.PageResponse;
import school_management_system.com.school_management_system.common.security.CurrentUserProvider;
import school_management_system.com.school_management_system.enrollment.StudentSummary;
import school_management_system.com.school_management_system.student.Student;
import school_management_system.com.school_management_system.student.StudentNotFoundException;
import school_management_system.com.school_management_system.student.StudentRepository;

@Service
public class InvoiceServiceImpl implements InvoiceService {

    private final InvoiceRepository invoiceRepository;
    private final StudentRepository studentRepository;
    private final PaymentRepository paymentRepository;
    private final CurrentUserProvider currentUserProvider;

    public InvoiceServiceImpl(
            InvoiceRepository invoiceRepository,
            StudentRepository studentRepository,
            PaymentRepository paymentRepository,
            CurrentUserProvider currentUserProvider) {
        this.invoiceRepository = invoiceRepository;
        this.studentRepository = studentRepository;
        this.paymentRepository = paymentRepository;
        this.currentUserProvider = currentUserProvider;
    }

    @Override
    public InvoiceResponse create(InvoiceRequest request) {
        Invoice invoice = new Invoice();
        invoice.setStudent(findStudent(request.getStudentId()));
        invoice.setDescription(request.getDescription());
        invoice.setAmount(request.getAmount());
        invoice.setDueDate(request.getDueDate());
        invoice.setStatus(InvoiceStatus.UNPAID);

        Invoice saved = invoiceRepository.save(invoice);
        return toResponse(saved);
    }

    @Override
    public InvoiceResponse getById(Long id) {
        Invoice invoice = invoiceRepository.findById(id)
                .orElseThrow(() -> new InvoiceNotFoundException(id));
        assertCanAccess(invoice.getStudent().getId());
        return toResponse(invoice);
    }

    @Override
    public PageResponse<InvoiceResponse> getAll(int page, int size) {
        Pageable pageable = PageRequest.of(page - 1, size);
        Page<Invoice> invoicePage;
        if (currentUserProvider.isStudent()) {
            invoicePage = invoiceRepository.findByStudentId(currentUserProvider.getOwnStudentId(), pageable);
        } else if (currentUserProvider.isParent()) {
            invoicePage = invoiceRepository.findByStudentIdIn(currentUserProvider.getOwnStudentIds(), pageable);
        } else {
            invoicePage = invoiceRepository.findAll(pageable);
        }
        Page<InvoiceResponse> responsePage = invoicePage.map(this::toResponse);
        return PageResponse.from(responsePage);
    }

    @Override
    public InvoiceResponse update(Long id, InvoiceRequest request) {
        Invoice invoice = invoiceRepository.findById(id)
                .orElseThrow(() -> new InvoiceNotFoundException(id));

        invoice.setStudent(findStudent(request.getStudentId()));
        invoice.setDescription(request.getDescription());
        invoice.setAmount(request.getAmount());
        invoice.setDueDate(request.getDueDate());

        Invoice saved = invoiceRepository.save(invoice);
        return toResponse(saved);
    }

    @Override
    public void delete(Long id) {
        if (!invoiceRepository.existsById(id)) {
            throw new InvoiceNotFoundException(id);
        }
        if (paymentRepository.existsByInvoiceId(id)) {
            throw new InvoiceHasPaymentsException(id);
        }
        invoiceRepository.deleteById(id);
    }

    //   ========================= Private Helper Methods ========================

    private void assertCanAccess(Long studentId) {
        if (currentUserProvider.isStudent() && !studentId.equals(currentUserProvider.getOwnStudentId())) {
            throw new AccessDeniedException("Students can only access their own invoices");
        }
        if (currentUserProvider.isParent() && !currentUserProvider.getOwnStudentIds().contains(studentId)) {
            throw new AccessDeniedException("Parents can only access their own children's invoices");
        }
    }

    private Student findStudent(Long studentId) {
        return studentRepository.findById(studentId)
                .orElseThrow(() -> new StudentNotFoundException(studentId));
    }

    private InvoiceResponse toResponse(Invoice invoice) {
        InvoiceResponse response = new InvoiceResponse();
        response.setId(invoice.getId());

        Student student = invoice.getStudent();
        response.setStudent(new StudentSummary(student.getId(), student.getFirstName(), student.getLastName()));

        if (invoice.getFeeStructure() != null) {
            response.setFeeStructureId(invoice.getFeeStructure().getId());
        }

        response.setDescription(invoice.getDescription());
        response.setAmount(invoice.getAmount());
        response.setDueDate(invoice.getDueDate());
        response.setStatus(invoice.getStatus());
        return response;
    }
}
