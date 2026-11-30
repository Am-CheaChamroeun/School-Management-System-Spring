package school_management_system.com.school_management_system.announcement;

import org.springframework.security.access.prepost.PreAuthorize;

import school_management_system.com.school_management_system.common.response.PageResponse;

public interface AnnouncementService {

    @PreAuthorize("hasAnyRole('ADMIN', 'TEACHER')")
    AnnouncementResponse create(AnnouncementRequest request);

    PageResponse<AnnouncementResponse> getMyFeed(int page, int size);

    @PreAuthorize("hasRole('ADMIN')")
    PageResponse<AnnouncementResponse> getAll(int page, int size);

    AnnouncementResponse getById(Long id);

    @PreAuthorize("hasAnyRole('ADMIN', 'TEACHER')")
    AnnouncementResponse update(Long id, AnnouncementRequest request);

    @PreAuthorize("hasAnyRole('ADMIN', 'TEACHER')")
    void delete(Long id);
}
