package school_management_system.com.school_management_system.emergencycontact;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import school_management_system.com.school_management_system.common.exception.ApiException;
import school_management_system.com.school_management_system.common.security.CurrentUserProvider;
import school_management_system.com.school_management_system.common.security.StudentAccessPolicy;
import school_management_system.com.school_management_system.student.Student;
import school_management_system.com.school_management_system.student.StudentNotFoundException;
import school_management_system.com.school_management_system.student.StudentRepository;

@Service
public class EmergencyContactServiceImpl implements EmergencyContactService {

    private final EmergencyContactRepository contactRepository;
    private final StudentRepository studentRepository;
    private final CurrentUserProvider currentUserProvider;

    public EmergencyContactServiceImpl(
            EmergencyContactRepository contactRepository,
            StudentRepository studentRepository,
            CurrentUserProvider currentUserProvider) {
        this.contactRepository = contactRepository;
        this.studentRepository = studentRepository;
        this.currentUserProvider = currentUserProvider;
    }

    @Override
    @Transactional(readOnly = true)
    public List<EmergencyContactResponse> getAll(Long studentId) {
        findStudent(studentId);
        StudentAccessPolicy.assertCanView(currentUserProvider, studentId);
        return contactRepository.findByStudent_IdOrderByPriorityAscIdAsc(studentId).stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    @Transactional
    public EmergencyContactResponse create(Long studentId, EmergencyContactRequest request) {
        EmergencyContact contact = new EmergencyContact();
        contact.setStudent(findStudent(studentId));
        apply(contact, request);
        return toResponse(contactRepository.save(contact));
    }

    @Override
    @Transactional
    public EmergencyContactResponse update(Long studentId, Long contactId, EmergencyContactRequest request) {
        EmergencyContact contact = find(studentId, contactId);
        apply(contact, request);
        return toResponse(contactRepository.save(contact));
    }

    @Override
    @Transactional
    public void delete(Long studentId, Long contactId) {
        contactRepository.delete(find(studentId, contactId));
    }

    //   ========================= Private Helper Methods ========================

    private Student findStudent(Long studentId) {
        return studentRepository.findById(studentId).orElseThrow(() -> new StudentNotFoundException(studentId));
    }

    // Looked up together with the student, so one student's URL cannot reach another's contact.
    private EmergencyContact find(Long studentId, Long contactId) {
        return contactRepository.findByIdAndStudent_Id(contactId, studentId)
                .orElseThrow(() -> ApiException.notFound("Emergency contact " + contactId + " was not found"));
    }

    private void apply(EmergencyContact contact, EmergencyContactRequest request) {
        contact.setName(request.name().trim());
        contact.setRelationship(request.relationship().trim());
        contact.setPhoneNumber(request.phoneNumber().trim());
        contact.setAlternatePhoneNumber(request.alternatePhoneNumber());
        contact.setPriority(request.priority() != null ? request.priority() : 1);
        contact.setNotes(request.notes());
    }

    private EmergencyContactResponse toResponse(EmergencyContact contact) {
        return new EmergencyContactResponse(contact.getId(), contact.getName(), contact.getRelationship(),
                contact.getPhoneNumber(), contact.getAlternatePhoneNumber(), contact.getPriority(), contact.getNotes());
    }
}
