package school_management_system.com.school_management_system.term;

import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;

public interface TermService {

    @PreAuthorize("hasRole('ADMIN')")
    TermResponse create(TermRequest request);

    TermResponse getById(Long id);

    List<TermResponse> getAll();

    TermResponse getCurrent();

    @PreAuthorize("hasRole('ADMIN')")
    TermResponse update(Long id, TermRequest request);

    @PreAuthorize("hasRole('ADMIN')")
    void delete(Long id);

    @PreAuthorize("hasRole('ADMIN')")
    TermResponse activate(Long id);

    @PreAuthorize("hasRole('ADMIN')")
    TermResponse openRegistration(Long id);

    @PreAuthorize("hasRole('ADMIN')")
    TermResponse closeRegistration(Long id);
}
